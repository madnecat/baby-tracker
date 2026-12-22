package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.legacy.testing.AliceAndBob
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** Les fiches créées à partir des prises de la 0.20, tapées à la main en français ou en anglais. */
class MedicationConversionTest {
    private val tolerances = Tolerances()

    private fun sheets(vararg doses: Pair<String, String>): List<ConvertedMedication> {
        val problems = Problems()
        val conversion = MedicationConversion(AliceAndBob.NOW, problems, tolerances)
        val person = PersonId.random()
        conversion.createSheets(
            doses.mapIndexed { i, (at, details) ->
                ReadEvent.of(LegacyEvent(i + 1L, "medication", at, at, details, 1, "2026-09-20 00:00:00", "2026-09-20 00:00:00")) to person
            },
        )
        assertEquals(emptyList(), problems.all)
        return conversion.medications
    }

    @Test
    fun `un nom suggere est reconnu en francais et en anglais, sans accent ni majuscule`() {
        val names = listOf("Paracétamol", "PARACETAMOL", "paracetamol").map { "2026-12-19T08:00:00Z" to """{"name":"$it"}""" }
        assertEquals("paracetamol", sheets(*names.toTypedArray()).single().medication.presetKey)
        assertEquals(listOf("ibuprofen", "vitamin_d", "iron", null), listOf("Ibuprofène", "vitamine D", "Fer", "Doliprane").map(::presetKeyOf))
    }

    @Test
    fun `un autre nom garde ses accents`() {
        assertEquals(2, sheets("2026-12-19T08:00:00Z" to """{"name":"Bébé calme"}""", "2026-12-19T09:00:00Z" to """{"name":"Bebe calme"}""").size)
    }

    @Test
    fun `une fiche dont le delai court encore n'est pas retiree`() {
        // Une ampoule tous les 90 jours, donnée il y a 45 jours ; puis il y a plus de 90 jours.
        assertNull(sheets("2026-11-05T08:00:00Z" to """{"name":"Vitamine D","intervalHours":2160}""").single().archivedAt)
        assertNotNull(sheets("2026-09-05T08:00:00Z" to """{"name":"Vitamine D","intervalHours":2160}""").single().archivedAt)
        assertNotNull(sheets("2026-11-05T08:00:00Z" to """{"name":"Vitamine D","intervalHours":6}""").single().archivedAt)
        assertNull(sheets("2026-11-25T08:00:00Z" to """{"name":"Vitamine D"}""").single().archivedAt)
    }

    @Test
    fun `les unites courantes deviennent celles de la v1`() {
        val units = listOf("mL" to "ml", "Gouttes" to "drop", "comprimé" to "tablet", "sachet" to "sachet")
        units.forEach { (typed, expected) -> assertEquals(expected, LegacyDetails("""{"doseAmount":1,"doseUnit":"$typed"}""").doseUnit()) }
    }

    @Test
    fun `un intervalle hors bornes est compte`() {
        assertNull(sheets("2026-12-19T08:00:00Z" to """{"name":"Autre","intervalHours":9000}""").single().medication.intervalMinutes)
        assertEquals(mapOf(Tolerance.INTERVAL_DROPPED to 1), tolerances.all)
    }
}
