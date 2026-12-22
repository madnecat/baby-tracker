package fr.candelaresi.serelina.domain.freezer

import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.fail

// Les règles de `freezerService.js` (0.20) et de `freezer.test.js`, au niveau de l'objet métier.
// Le 25 oct. 2026 à 10:00 UTC (12:00 à Paris) ; les poches de `bag(…)` périment à partir de ce jour.

class FreezerTest {
    private val paris = HouseholdTimezone.trusted("Europe/Paris")
    private val now = Instant.parse("2026-10-25T10:00:00Z")
    private val today = LocalDate.parse("2026-10-25")

    private fun freezer(vararg bags: FreezerBag, at: Instant = now) = Freezer(bags.toList(), paris, at)

    private fun newBag(ml: Int = 120, frozenOn: String? = null, expiresOn: String? = null, reference: Int? = null, notes: String? = null) =
        NewBagForm(ml, frozenOn?.let(LocalDate::parse), expiresOn?.let(LocalDate::parse), reference, notes)

    private fun <T> FreezerOutcome<T>.ok(): T = (this as? FreezerOutcome.Accepted)?.value ?: fail("refusé : $this")

    private fun FreezerOutcome<*>.refusal(): FreezerRefusal = (this as? FreezerOutcome.Refused)?.refusal ?: fail("accepté : $this")

    @Test
    fun `congeler - numero suivant, aujourd'hui, date limite a 4 mois`() {
        val first = freezer().freeze(FreezerBagId.random(), newBag()).ok()
        assertEquals(1, first.reference)
        assertEquals(today to LocalDate.parse("2027-02-25"), first.frozenOn to first.expiresOn)
        assertEquals(BagStatus.FROZEN, first.status)
        // Le numéro suivant ne revient jamais en arrière, même si la poche n° 7 est utilisée.
        assertEquals(8, freezer(bag(7, 50, 10, BagStatus.USED)).freeze(FreezerBagId.random(), newBag()).ok().reference)
        // 31 oct. + 4 mois = 28 févr.
        assertEquals(LocalDate.parse("2027-02-24"), freezer().freeze(FreezerBagId.random(), newBag(frozenOn = "2026-10-24")).ok().expiresOn)
        assertEquals(LocalDate.parse("2027-02-28"), LocalDate.parse("2026-10-31").plusMonths(Freezer.SHELF_LIFE_MONTHS))
    }

    @Test
    fun `congeler - les refus`() {
        val f = freezer(bag(3, 50, 10))
        assertEquals("quantityMl", f.freeze(FreezerBagId.random(), newBag(ml = 0)).refusal().field)
        assertEquals("quantityMl", f.freeze(FreezerBagId.random(), newBag(ml = 501)).refusal().field)
        assertEquals("frozenOn", f.freeze(FreezerBagId.random(), newBag(frozenOn = "2026-10-26")).refusal().field)
        assertEquals("expiresOn", f.freeze(FreezerBagId.random(), newBag(frozenOn = "2026-10-20", expiresOn = "2026-10-19")).refusal().field)
        assertEquals("expiresOn", f.freeze(FreezerBagId.random(), newBag(frozenOn = "2026-06-01")).refusal().field)
        assertEquals("reference", f.freeze(FreezerBagId.random(), newBag(reference = 14)).refusal().field)
        assertEquals(FreezerProblem.REFERENCE_TAKEN, f.freeze(FreezerBagId.random(), newBag(reference = 3)).refusal().problem)
        assertEquals("notes", f.freeze(FreezerBagId.random(), newBag(notes = "x".repeat(201))).refusal().field)
        assertEquals("notes", f.freeze(FreezerBagId.random(), newBag(notes = "a\u0007b")).refusal().field)
        // Un numéro tapé : jusqu'à 10 au-dessus du plus grand, jamais celui d'une poche déjà numérotée (0.20).
        assertEquals(13, f.freeze(FreezerBagId.random(), newBag(reference = 13)).ok().reference)
        assertEquals(FreezerProblem.REFERENCE_TAKEN, freezer(bag(2, 50, 10, BagStatus.USED)).freeze(FreezerBagId.random(), newBag(reference = 2)).refusal().problem)
        assertEquals(FreezerProblem.REFERENCE_TAKEN, freezer(bag(2, 50, -3)).freeze(FreezerBagId.random(), newBag(reference = 2)).refusal().problem)
        assertNull(f.freeze(FreezerBagId.random(), newBag(notes = "  ")).ok().notes)
    }

    @Test
    fun `modifier - le jour de congelation deplace la date limite, sauf si elle est donnee`() {
        val b = bag(1, 50, 10)
        val f = freezer(b, bag(2, 60, 20))
        val moved = f.edit(b.id, BagChanges(frozenOn = LocalDate.parse("2026-10-01"))).ok()
        assertEquals(LocalDate.parse("2027-02-01"), moved.expiresOn)
        val both = f.edit(b.id, BagChanges(frozenOn = LocalDate.parse("2026-10-01"), expiresOn = LocalDate.parse("2026-11-30"))).ok()
        assertEquals(LocalDate.parse("2026-11-30"), both.expiresOn)
        assertEquals(90, f.edit(b.id, BagChanges(quantityMl = 90)).ok().quantityMl)
        assertEquals(FreezerProblem.REFERENCE_TAKEN, f.edit(b.id, BagChanges(reference = 2)).refusal().problem)
        assertEquals(1, f.edit(b.id, BagChanges(reference = 1)).ok().reference)
        assertNull(freezer(b.copy(notes = "gauche")).edit(b.id, BagChanges(notes = "")).ok().notes)
        assertEquals("gauche", freezer(b.copy(notes = "gauche")).edit(b.id, BagChanges(quantityMl = 40)).ok().notes)
    }

    @Test
    fun `modifier ou jeter une poche sortie ou perimee - refuse`() {
        val used = bag(1, 50, 10, BagStatus.USED)
        val expired = bag(2, 50, -1)
        val f = freezer(used, expired)
        assertEquals(FreezerProblem.NOT_FROZEN, f.edit(used.id, BagChanges(quantityMl = 10)).refusal().problem)
        assertEquals(FreezerProblem.NOT_FROZEN, f.discard(expired.id).refusal().problem)
        assertEquals(FreezerProblem.UNKNOWN_BAG, f.discard(FreezerBagId.random()).refusal().problem)
    }

    @Test
    fun `jeter - la poche passe jetee, avec l'heure`() {
        val b = bag(1, 50, 10)
        val gone = freezer(b).discard(b.id).ok()
        assertEquals(BagStatus.DISCARDED to now, gone.status to gone.statusAt)
    }

    @Test
    fun `perimee se calcule a la lecture - le dernier jour compte encore`() {
        val lastDay = bag(1, 50, 0)
        val past = bag(2, 50, -1)
        val f = freezer(lastDay, past, bag(3, 50, 7), bag(4, 50, 8))
        assertEquals(listOf(1, 3, 4), f.inFreezer().map { it.reference })
        assertEquals(listOf(1, 3), f.expiringSoon().map { it.reference })
        assertEquals(BagStatus.EXPIRED, past.shownStatus(today))
        assertEquals(listOf(2), f.history().map { it.reference })
        // Périmée au lendemain de sa date, minuit à Paris (22:00 UTC : encore l'heure d'été le 25 oct. 2026 à minuit).
        assertEquals(Instant.parse("2026-10-24T22:00:00Z"), f.closedAt(past))
        // Jetée dans la 0.20, sans date de sortie : pas « périmée » dans le futur.
        val thrown = bag(5, 50, 30, BagStatus.DISCARDED).copy(statusAt = null)
        assertEquals(now, freezer(thrown).closedAt(thrown))
    }

    @Test
    fun `decongeler - tout ou rien`() {
        val a = bag(1, 50, 10)
        val b = bag(2, 60, 10)
        val used = bag(3, 70, 10, BagStatus.USED)
        val f = freezer(a, b, used)
        val thawed = f.thaw(listOf(a.id, b.id)).ok()
        assertEquals(listOf(BagStatus.USED, BagStatus.USED), thawed.map { it.status })
        assertEquals(FreezerProblem.NOT_FROZEN, f.thaw(listOf(a.id, used.id)).refusal().problem)
        assertEquals("bagIds", f.thaw(emptyList()).refusal().field)
        assertEquals("bagIds", f.thaw(listOf(a.id, a.id)).refusal().field)
    }

    @Test
    fun `annuler une decongelation - pendant une heure, si la date n'est pas passee`() {
        val thawedAt = now.minusSeconds(59 * 60)
        val recent = bag(1, 50, 10, BagStatus.USED).copy(statusAt = thawedAt)
        val old = bag(2, 50, 10, BagStatus.USED).copy(statusAt = now.minusSeconds(61 * 60))
        val f = freezer(recent, old)
        assertEquals(thawedAt.plusSeconds(3600), f.undoableUntil(recent))
        assertNull(f.undoableUntil(old))
        val back = f.unthaw(listOf(recent.id)).ok().single()
        assertEquals(BagStatus.FROZEN to null, back.status to back.statusAt)
        assertEquals(FreezerProblem.UNDO_UNAVAILABLE, f.unthaw(listOf(recent.id, old.id)).refusal().problem)
        val stillFrozen = bag(3, 50, 10)
        assertEquals(FreezerProblem.UNDO_UNAVAILABLE, freezer(stillFrozen).unthaw(listOf(stillFrozen.id)).refusal().problem)
        // Le numéro a été repris par une nouvelle poche entre-temps.
        val taken = freezer(recent, bag(1, 80, 30).copy(id = FreezerBagId.random()))
        assertEquals(FreezerProblem.REFERENCE_TAKEN, taken.unthaw(listOf(recent.id)).refusal().problem)
    }

    @Test
    fun `decongelee le soir de son dernier jour - l'annulation s'arrete a minuit`() {
        // 21:30 UTC = 23:30 à Paris (heure d'été jusqu'au 25 oct. 3:00) ; la poche périme ce jour-là.
        val late = Instant.parse("2026-10-24T21:30:00Z")
        val thawed = bag(1, 50, -1, BagStatus.USED).copy(statusAt = late)
        val f = freezer(thawed, at = late.plusSeconds(10 * 60))
        assertEquals(Instant.parse("2026-10-24T22:00:00Z"), f.undoableUntil(thawed))
        assertEquals(FreezerProblem.UNDO_UNAVAILABLE, freezer(thawed, at = late.plusSeconds(40 * 60)).unthaw(listOf(thawed.id)).refusal().problem)
    }

    @Test
    fun `l'historique - la plus recente d'abord, 30 au plus`() {
        val bags = (1..40).map { bag(it, 50, 10, BagStatus.USED).copy(statusAt = now.minusSeconds(it * 3600L)) }
        val history = freezer(*bags.toTypedArray()).history()
        assertEquals(30, history.size)
        assertEquals((1..30).toList(), history.map { it.reference })
    }

    @Test
    fun `planifier - cible hors plage refusee`() {
        assertEquals("targetMl", freezer().plan(0).refusal().field)
        assertEquals("targetMl", freezer().plan(2_001).refusal().field)
        assertEquals(false, freezer().plan(100).ok().enough)
    }
}
