package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.legacy.testing.AliceAndBob
import java.math.BigDecimal
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Les valeurs inhabituelles que la 0.20 a pu écrire : son serveur ne vérifiait pas `details`. */
class EventConversionTest {
    private val tolerances = Tolerances()

    private fun convert(type: String, details: String, end: String? = START, medication: MedicationDose? = null): ConvertedEvent =
        ReadEvent.of(LegacyEvent(1, type, START, end, details, 1, "2026-09-20 00:00:00", "2026-09-20 00:00:00"))
            .convert(PersonId.random(), medication, null, AliceAndBob.NOW, tolerances)

    private fun details(type: String, details: String, end: String? = START) = convert(type, details, end).event.details.toJson().toString()

    private fun reason(type: String, details: String, end: String? = START) = assertFailsWith<Rejected> { convert(type, details, end) }.reason

    @Test
    fun `les instants - ISO avec Z ou format de SQLite, rien d'autre`() {
        assertEquals(Instant.parse("2026-09-20T08:00:00Z"), legacyInstant("2026-09-20 08:00:00", "x"))
        assertEquals(Instant.parse("2026-09-20T08:00:00.123Z"), legacyInstant("2026-09-20T08:00:00.123Z", "x"))
        listOf("2026-09-20T08:00:00", "2026-09-20T08:00:00+01:00", "2026-09-20", "", "hier").forEach {
            assertEquals("x : date ou heure illisible", assertFailsWith<Rejected> { legacyInstant(it, "x") }.reason)
        }
    }

    @Test
    fun `une tetee avec des details abimes garde ses heures`() {
        val odd = """{"tags":"efficient","afterFeed":"asleep","pauses":[7,{"from":"x"},{"from":"2026-12-20T07:00:00.000Z","to":"2026-12-20T08:02:00.000Z"}]}"""
        assertEquals("""{"pauses":[{"from":"2026-12-20T08:00:00Z","to":"2026-12-20T08:02:00Z"}]}""", details("breastfeeding", odd, end = "2026-12-20T08:10:00.000Z"))
        assertEquals("details.side : côté inconnu", reason("breastfeeding", """{"side":"top"}""", end = "2026-12-20T08:10:00.000Z"))
    }

    @Test
    fun `des pauses qui se chevauchent n'en font qu'une`() {
        // La première, restée ouverte, dure jusqu'à la fin et couvre la seconde.
        val overlapping = """{"side":"left","pauses":[{"from":"2026-12-20T08:02:00.000Z"},{"from":"2026-12-20T08:04:00.000Z","to":"2026-12-20T08:09:00.000Z"}]}"""
        assertEquals(
            """{"firstSide":"left","sides":{"left":120,"right":0},"pauses":[{"from":"2026-12-20T08:02:00Z","to":"2026-12-20T08:10:00Z"}]}""",
            details("breastfeeding", overlapping, end = "2026-12-20T08:10:00.000Z"),
        )
        assertEquals(mapOf(Tolerance.PAUSES_CHANGED to 1), tolerances.all)
    }

    @Test
    fun `une saisie sans duree finit a son debut, un minuteur doit avoir une fin`() {
        assertEquals(Instant.parse(START), convert("bottle", """{"volumeMl":90,"contents":"mixed"}""", end = null).event.endedAt)
        listOf("breastfeeding", "sleep", "outing", "contraction").forEach { assertTrue(reason(it, "{}", end = null).startsWith("minuteur en cours")) }
        assertTrue(reason("sleep", "{}", end = "2026-12-20T07:00:00.000Z").startsWith("heures refusées"))
    }

    @Test
    fun `le lieu d'une sortie est nettoye et coupe`() {
        val end = "2026-12-20T09:00:00.000Z"
        assertEquals("""{"location":"Parc du lac"}""", details("outing", """{"location":" Parc\ndu lac "}""", end))
        assertEquals("""{"location":"${"é".repeat(100)}"}""", details("outing", """{"location":"${"é".repeat(130)}"}""", end))
        assertEquals("{}", details("outing", """{"location":"  "}""", end))
    }

    @Test
    fun `une dose de zero est une dose vide`() {
        val dose = MedicationDose(MedicationId.random(), LegacyDetails("""{"doseAmount":0}""").dose(), "ml")
        assertEquals("""{"doseUnit":"ml"}""", convert("medication", "{}", medication = dose).event.details.toJson().toString())
        assertNull(LegacyDetails("""{"doseAmount":0,"doseUnit":"mg"}""").doseUnit())
        assertEquals(BigDecimal("0.333"), LegacyDetails("""{"doseAmount":0.33333}""").dose())
    }

    @Test
    fun `des details illisibles sont refuses sans les montrer`() {
        listOf("Alice", "[1]", "\"x\"", "").forEach { assertEquals("details : illisible", reason("sleep", it, end = "2026-12-20T09:00:00.000Z")) }
        assertEquals("details.volumeMl : ce n'est pas un nombre", reason("bottle", """{"volumeMl":"Alice"}"""))
        assertEquals("details.volumeMl : format inattendu", reason("bottle", """{"volumeMl":{"a":1}}"""))
        assertEquals("type inconnu", reason("milestone", "{}"))
        assertTrue(reason("diaper", "{}").startsWith("refusée par la v1.0"))
    }

    private companion object {
        const val START = "2026-12-20T08:00:00.000Z"
    }
}
