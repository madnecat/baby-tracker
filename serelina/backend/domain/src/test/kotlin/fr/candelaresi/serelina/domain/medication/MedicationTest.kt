package fr.candelaresi.serelina.domain.medication

import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import java.math.BigDecimal
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class MedicationTest {
    private val now: Instant = Instant.parse("2026-12-21T14:00:00Z")
    private val paris = checkNotNull(HouseholdTimezone.parse("Europe/Paris"))

    private fun at(time: String) = Instant.parse("2026-12-21T${time}Z")

    private fun form(
        name: String? = "Sirop",
        dose: String? = "2.5",
        unit: String? = "ml",
        interval: Int? = 360,
        daily: Boolean = false,
        max: Int? = 4,
    ) = MedicationForm(name, dose?.let(::BigDecimal), unit, interval, daily, max)

    private fun create(form: MedicationForm, preset: String? = null) =
        Medication.create(MedicationId.random(), PersonId.random(), preset, form)

    private fun MedicationResult.ok(): Medication = (this as? MedicationResult.Valid)?.medication ?: fail("refusée : $this")

    private fun MedicationResult.field(): String = (this as? MedicationResult.Invalid)?.problem?.field ?: fail("acceptée : $this")

    @Test
    fun `un nom suggere ne donne que le nom, le reste vient du formulaire`() {
        val med = create(form(name = "ignoré"), preset = "paracetamol").ok()
        assertEquals("Paracetamol", med.name)
        assertEquals("paracetamol", med.presetKey)
        assertEquals("presetKey", create(form(), preset = "nope").field())
        val bare = create(MedicationForm(name = null, doseAmount = null, doseUnit = null, intervalMinutes = null, daily = false, maxDosesPer24h = null), preset = "paracetamol").ok()
        assertNull(bare.doseAmount)
        assertNull(bare.intervalMinutes)
        assertNull(bare.maxDosesPer24h)
        assertEquals(listOf("paracetamol", "ibuprofen", "vitamin_d", "iron"), MedicationPresets.all.map { it.key })
    }

    @Test
    fun `Autre demande un nom court sans caractere de controle`() {
        assertEquals("name", create(form(name = "  ")).field())
        assertEquals("name", create(form(name = "a".repeat(101))).field())
        assertEquals("name", create(form(name = "Si\u0000rop")).field())
        assertEquals("Sirop", create(form(name = "  Sirop ")).ok().name)
    }

    @Test
    fun `regle - intervalle ou une fois par jour ou a la demande`() {
        assertEquals("intervalMinutes", create(form(daily = true, max = null)).field())
        assertEquals("maxDosesPer24h", create(form(interval = null, daily = true)).field())
        assertEquals("intervalMinutes", create(form(interval = 5)).field())
        assertEquals("maxDosesPer24h", create(form(max = 0)).field())
        assertEquals("doseAmount", create(form(dose = "0")).field())
        assertEquals("doseAmount", create(form(dose = "1.0005")).field())
        val onDemand = create(form(interval = null, max = null, dose = null, unit = null)).ok()
        assertNull(onDemand.intervalMinutes)
        assertNull(onDemand.doseAmount)
    }

    @Test
    fun `modifier garde le preregalage et son nom`() {
        val med = create(form(), preset = "paracetamol").ok()
        val edited = med.edit(form(name = "autre", interval = 240, max = 5)).ok()
        assertEquals("Paracetamol", edited.name)
        assertEquals(240, edited.intervalMinutes)
        assertEquals(med.id, edited.id)
    }

    @Test
    fun `prochaine dose - derniere prise plus l'intervalle, a l'heure reelle`() {
        val med = create(form()).ok()
        val never = med.stateAt(emptyList(), now, paris)
        assertTrue(never.canGiveNow)
        assertNull(never.nextPossibleAt)
        val state = med.stateAt(listOf(at("12:50:00")), now, paris)
        assertFalse(state.canGiveNow)
        assertEquals(at("18:50:00"), state.nextPossibleAt)
        assertEquals(1, state.dosesLast24h)
        val passed = med.stateAt(listOf(at("07:00:00")), now, paris)
        assertTrue(passed.canGiveNow)
        assertEquals(at("13:00:00"), passed.nextPossibleAt)
    }

    @Test
    fun `maximum sur 24 h - la premiere prise qui sort de la fenetre`() {
        val med = create(form(interval = 60, max = 3)).ok()
        val doses = listOf(Instant.parse("2026-12-20T13:00:00Z"), at("08:00:00"), at("11:00:00"), at("13:00:00"))
        val state = med.stateAt(doses, now, paris)
        assertEquals(3, state.dosesLast24h)
        assertFalse(state.canGiveNow)
        assertEquals(Instant.parse("2026-12-22T08:00:00Z"), state.nextPossibleAt)
    }

    @Test
    fun `une fois par jour - jour du fuseau du foyer`() {
        val med = create(form(interval = null, daily = true, max = null)).ok()
        val yesterdayLate = Instant.parse("2026-12-20T22:30:00Z") // 23 h 30 à Paris, la veille
        val before = med.stateAt(listOf(yesterdayLate), now, paris)
        assertEquals(false, before.givenToday)
        assertTrue(before.canGiveNow)
        val given = med.stateAt(listOf(at("07:00:00")), now, paris)
        assertEquals(true, given.givenToday)
        assertFalse(given.canGiveNow)
        assertEquals(Instant.parse("2026-12-21T23:00:00Z"), given.nextPossibleAt) // minuit à Paris
    }

    @Test
    fun `a la demande sans maximum - toujours possible`() {
        val med = create(form(interval = null, max = null)).ok()
        val state = med.stateAt(listOf(at("13:59:00")), now, paris)
        assertTrue(state.canGiveNow)
        assertNull(state.nextPossibleAt)
        assertNull(state.givenToday)
    }

    @Test
    fun `deux prises a la meme heure comptent deux fois`() {
        val med = create(form(interval = 60, max = 2)).ok()
        val state = med.stateAt(listOf(at("13:00:00"), at("13:00:00")), now, paris)
        assertEquals(2, state.dosesLast24h)
        assertFalse(state.canGiveNow)
        assertEquals(listOf(at("13:00:00"), at("13:00:00")), state.recentDoses)
    }

    @Test
    fun `changement d'heure - une fois par jour et intervalle`() {
        val daily = create(form(interval = null, daily = true, max = null)).ok()
        // 29 mars 2026, Paris passe à l'heure d'été : la journée dure 23 h, minuit du lendemain est à 22:00 UTC.
        val summer = daily.stateAt(listOf(Instant.parse("2026-03-29T07:00:00Z")), Instant.parse("2026-03-29T12:00:00Z"), paris)
        assertEquals(Instant.parse("2026-03-29T22:00:00Z"), summer.nextPossibleAt)
        // 25 octobre 2026, retour à l'heure d'hiver : la journée dure 25 h, minuit du lendemain est à 23:00 UTC.
        val winter = daily.stateAt(listOf(Instant.parse("2026-10-24T22:30:00Z")), Instant.parse("2026-10-25T12:00:00Z"), paris)
        assertEquals(true, winter.givenToday)
        assertEquals(Instant.parse("2026-10-25T23:00:00Z"), winter.nextPossibleAt)
        // Un intervalle se compte en vraies heures, à travers le changement d'heure.
        val syrup = create(form(interval = 360)).ok()
        val across = syrup.stateAt(listOf(Instant.parse("2026-03-29T00:30:00Z")), Instant.parse("2026-03-29T03:00:00Z"), paris)
        assertEquals(Instant.parse("2026-03-29T06:30:00Z"), across.nextPossibleAt)
    }

    @Test
    fun `une prise notee un peu dans le futur compte`() {
        val med = create(form(interval = 60, max = null)).ok()
        val state = med.stateAt(listOf(at("14:03:00")), now, paris)
        assertEquals(1, state.dosesLast24h)
        assertEquals(at("15:03:00"), state.nextPossibleAt)
    }

    @Test
    fun `un intervalle peut aller jusqu'a un trimestre`() {
        assertEquals(92 * 24 * 60, create(form(interval = 92 * 24 * 60, max = null)).ok().intervalMinutes)
        assertEquals("intervalMinutes", create(form(interval = 92 * 24 * 60 + 1, max = null)).field())
    }
}
