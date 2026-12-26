package fr.candelaresi.serelina.app.today

import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.freezer.frozen
import fr.candelaresi.serelina.app.freezer.thaw
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import io.ktor.client.HttpClient
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// Aujourd'hui (B-112). Foyer à Paris, plage de nuit 19:00 → 07:00 (par défaut). Le 29 mars 2026 est le passage à
// l'heure d'été : la nuit va du 28 à 18:00Z (19:00 CET) au 29 à 05:00Z (07:00 CEST).
class TodayTest {
    private val paracetamol = MedicationRequest(presetKey = "paracetamol", doseAmount = 2.5, doseUnit = "ml", intervalMinutes = 360, maxDosesPer24h = 4)

    /** Une nuit de Léa : deux sommeils, une tétée des deux côtés (gauche d'abord), une couche, 38,1 °C et une dose. */
    private suspend fun HttpClient.night(parent: fr.candelaresi.serelina.app.household.Someone, lea: String, wokeAt: String?) {
        newEvent(parent, putRequest(lea, "sleep", "2026-03-28T18:30:00Z", "2026-03-28T22:00:00Z"))
        newEvent(parent, putRequest(lea, "breastfeeding", "2026-03-28T22:00:00Z", "2026-03-28T22:20:00Z", """{"firstSide":"left","sides":{"left":600,"right":600}}"""))
        newEvent(parent, putRequest(lea, "sleep", "2026-03-28T22:25:00Z", wokeAt ?: "2026-03-29T01:00:00Z"))
        newEvent(parent, putRequest(lea, "temperature", "2026-03-29T00:00:00Z", details = """{"tenthsC":381}"""))
        val syrup = newMedication(parent, lea, paracetamol)
        newEvent(parent, putRequest(lea, "medication", "2026-03-28T23:50:00Z", medicationId = syrup.id))
        newEvent(parent, putRequest(lea, "diaper", "2026-03-29T01:05:00Z", details = """{"wet":true}"""))
    }

    @Test
    fun `la nuit - le bloc de nuit et les minuteurs seuls, cote suggere, + pre-rempli, au reveil, fievre en tete`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.night(parent, lea, wokeAt = null)
            client.newEvent(parent, putRequest(lea, "sleep", "2026-03-29T01:10:00Z", null))

            val today = client.todayOf(parent, lea)
            assertEquals("night" to "night", today.mode to today.moment)
            // Le bloc de nuit seul, avec les minuteurs en cours : aucune autre carte (décision de Thomas du 21 déc.).
            assertEquals(listOf("timers"), today.cards)
            assertEquals("sleep", today.timers?.single()?.type)
            assertNull(today.fever)
            assertNull(today.last24h)
            val night = assertNotNull(today.night)
            assertEquals("right" to "right", night.lastFeedSide to night.suggestedSide)
            val tonight = assertNotNull(night.tonight)
            assertEquals(listOf(385L, 2L, 210L), listOf(tonight.sleepMinutes, tonight.wakings.toLong(), tonight.longestSleepMinutes))
            assertEquals("right" to 381, today.quickEntry.suggestedSide to today.quickEntry.lastTemperatureTenthsC)
            assertEquals(listOf("breastfeeding", "bottle", "diaper", "sleep", "medication", "temperature"), today.quickEntry.types)

            // 07:30 à Paris (05:30Z) : la nuit est finie, Léa dort encore ; minuteur et fièvre en tête.
            clock.now = Instant.parse("2026-03-29T05:30:00Z")
            val morning = client.todayOf(parent, lea)
            assertEquals("day" to "morning", morning.mode to morning.moment)
            assertEquals(listOf("timers", "fever"), morning.cards.take(2))
            val fever = assertNotNull(morning.fever)
            assertEquals(381 to "2026-03-29T00:00:00Z", fever.tenthsC to fever.measuredAt)
            assertEquals("paracetamol" to "2026-03-28T23:50:00Z", fever.lastDose?.presetKey to fever.lastDose?.givenAt)
            assertEquals("asleep", morning.nextSleep?.state)
            val last24h = assertNotNull(morning.last24h)
            assertEquals(listOf(1, 1, 1, 1), listOf(last24h.feeds, last24h.diapers, last24h.medications, last24h.temperatures))
            assertEquals(listOf("sleep", "diaper"), last24h.latest.map { it.type })
            assertEquals("2026-03-29T05:50:00Z", morning.upcoming?.single()?.possibleAt)
        }
    }

    @Test
    fun `la nuit - un enfant au biberon, le bloc donne le dernier biberon`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.newEvent(parent, putRequest(lea, "bottle", "2026-03-29T00:30:00Z", details = """{"volumeMl":120,"contents":"formula"}"""))

            val night = assertNotNull(client.todayOf(parent, lea).night)
            assertEquals("bottle", night.lastFeed?.type)
            assertNull(night.lastFeedSide)
            assertNull(night.suggestedSide)
        }
    }

    @Test
    fun `le matin - resume de la nuit en tete, fievre ancienne absente, cartes masquees et ordre fixe`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock(Instant.parse("2026-03-29T06:30:00Z")) // 08:30 à Paris
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.night(parent, lea, wokeAt = "2026-03-29T05:00:00Z")

            val today = client.todayOf(parent, lea)
            assertEquals("day" to "morning", today.mode to today.moment)
            assertEquals(listOf("nightSummary", "nextSleep", "last24h", "lastTimes"), today.cards)
            val summary = assertNotNull(today.nightSummary)
            assertEquals("2026-03-29" to "2026-03-28T18:00:00Z", summary.morning to summary.from)
            assertEquals(listOf(605L, 1L, 395L), listOf(summary.sleepMinutes, summary.wakings.toLong(), summary.longestSleepMinutes))
            assertEquals(listOf(1, 1, 1), listOf(summary.feeds, summary.diapers, summary.medications))
            assertNull(today.fever) // 38,1 °C mesuré il y a 6 h 30
            assertEquals("2026-03-29T05:00:00Z", today.lastTimes?.wokeAt)

            val prefs = PatchDisplayPreferencesRequest(todayCards = TodayCardsPreferences("fixed", order = listOf("lastTimes", "nextSleep"), hidden = listOf("last24h")))
            assertEquals(200, client.savePreferences(parent, prefs).status.value)
            assertEquals(listOf("lastTimes", "nextSleep", "nightSummary"), client.todayOf(parent, lea).cards)
        }
    }

    @Test
    fun `le premier matin - pas de resume d'une nuit que personne n'a notee`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox, clock = TestClock(Instant.parse("2026-03-29T06:30:00Z")))) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val today = client.todayOf(parent, client.newChild(parent).id)
            assertEquals("morning", today.moment)
            assertEquals(listOf("firstDay", "nextSleep", "last24h"), today.cards)
            assertNull(today.nightSummary)
        }
    }

    @Test
    fun `premier jour, aucun enfant, contractions et medicaments d'un parent`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }.id
            assertEquals(listOf("noChild", "last24h"), client.todayOf(parent, adult).cards)

            val lea = client.newChild(parent).id
            val first = client.todayOf(parent, lea)
            // La nuit : le bloc de nuit, et seulement l'état « premier jour » (pas d'écran vide).
            assertEquals(listOf("firstDay"), first.cards)
            assertNotNull(first.night)

            client.setFeature(parent, adult, "contractions", true)
            client.newEvent(parent, putRequest(adult, "contraction", "2026-03-29T01:08:00Z", "2026-03-29T01:09:00Z"))
            client.newEvent(parent, putRequest(adult, "contraction", "2026-03-29T01:20:00Z", "2026-03-29T01:21:00Z"))
            val pills = client.newMedication(parent, adult, paracetamol.copy(doseAmount = 1.0, doseUnit = "g"))
            client.newEvent(parent, putRequest(adult, "medication", "2026-03-29T01:00:00Z", medicationId = pills.id))
            val mine = client.todayOf(parent, adult)
            // « possible à 07:00 » est dans la carte Médicaments (H1.14) : pas d'« À venir » en double.
            assertEquals(listOf("contractionsLastHour", "medications", "last24h"), mine.cards)
            assertEquals("2026-03-29T07:00:00Z", mine.medications?.single()?.state?.nextPossibleAt)
            assertEquals(listOf(pills.id to pills.name), mine.last24h?.medicationNames?.map { it.id to it.name })
            assertEquals(2 to 2, mine.contractionsLastHour?.lastHour?.count to mine.contractionsLastHour?.seriesCount)
            // « écart 12 min » : de début à début.
            assertEquals(720L, mine.contractionsLastHour?.seriesGaps?.lastSeconds)
            assertEquals(listOf("medication", "temperature", "contraction"), mine.quickEntry.types)
        }
    }

    @Test
    fun `aidant - enfants seulement, cartes de son mode, carte congelateur, pas de poche a congeler`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock(Instant.parse("2026-03-29T10:00:00Z")) // midi à Paris : le jour
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }.id
            val lea = client.newChild(parent).id
            client.newEvent(parent, putRequest(lea, "diaper", "2026-03-29T01:05:00Z", details = """{"dirty":true}"""))
            client.frozen(parent, 120)
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")

            assertEquals(404, client.today(nanny, adult).status.value)
            val today = client.todayOf(nanny, lea)
            // La frise des 24 h aussi (H5.8 fait foi sur H1.11).
            assertEquals(listOf("nextSleep", "last24h", "lastTimes", "freezer"), today.cards)
            assertEquals(1, today.last24h?.diapers)
            assertEquals(1 to 120, today.freezer?.bagCount to today.freezer?.totalMl)
            assertNull(today.quickEntry.freezerNextReference)
            assertEquals(2, client.todayOf(parent, lea).quickEntry.freezerNextReference)
        }
    }

    @Test
    fun `la nuit - l'aidant garde sa carte congelateur et peut decongeler, le parent n'a que le bloc de nuit`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock(Instant.parse("2026-03-29T01:30:00Z")) // 03:30 à Paris : la nuit
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            client.newEvent(parent, putRequest(lea, "diaper", "2026-03-29T01:05:00Z", details = """{"dirty":true}"""))
            val bag = client.frozen(parent, 120)
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")

            val before = client.todayOf(nanny, lea)
            assertEquals("night" to listOf("freezer"), before.mode to before.cards)
            assertNotNull(before.night)
            assertEquals(1 to 120, before.freezer?.bagCount to before.freezer?.totalMl)
            assertEquals(emptyList(), client.todayOf(parent, lea).cards)

            // Il décongèle la dernière poche : la carte reste, pour « Annuler ».
            assertEquals(200, client.thaw(nanny, bag.id).status.value)
            assertEquals(0, client.todayOf(nanny, lea).freezer?.bagCount)
        }
    }

    @Test
    fun `carte congelateur de l'aidant - une poche, ou une decongelation a lui encore annulable, sinon rien`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock(Instant.parse("2026-03-29T10:00:00Z"))
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val parent = client.someone(mailbox)
            val lea = client.newChild(parent).id
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            suspend fun bagCountOnCard(): Int? {
                val today = client.todayOf(nanny, lea)
                assertEquals(today.freezer != null, "freezer" in today.cards)
                return today.freezer?.bagCount
            }

            // Congélateur vide : pas de carte pour l'aidant ; le + du parent propose déjà la première poche.
            assertNull(bagCountOnCard())
            assertEquals(1, client.todayOf(parent, lea).quickEntry.freezerNextReference)
            // Sur sa propre fiche aussi : la tuile « Congeler une poche » est là quelle que soit la personne.
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }.id
            assertEquals(1, client.todayOf(parent, adult).quickEntry.freezerNextReference)
            // La dernière poche prise par le parent : l'aidant ne peut pas l'annuler, rien à lui montrer.
            val first = client.frozen(parent, 120)
            assertEquals(1, bagCountOnCard())
            assertEquals(200, client.thaw(parent, first.id).status.value)
            assertNull(bagCountOnCard())
            // Prise par lui : la carte reste une heure, pour « Annuler ».
            val second = client.frozen(parent, 90)
            assertEquals(200, client.thaw(nanny, second.id).status.value)
            assertEquals(0, bagCountOnCard())
            clock.advance(Duration.ofMinutes(61))
            assertNull(bagCountOnCard())
        }
    }
}
