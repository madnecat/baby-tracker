package fr.candelaresi.serelina.domain.growth

import fr.candelaresi.serelina.domain.GrowthMeasurementId
import fr.candelaresi.serelina.domain.PersonId
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.fail

class GrowthMeasurementTest {
    private val birth = LocalDate.parse("2026-01-12")
    private val today = LocalDate.parse("2026-03-29")

    private fun form(
        on: String = "2026-03-01",
        weight: Int? = 4_850,
        length: Int? = 560,
        head: Int? = null,
        notes: String? = null,
    ) = GrowthForm(LocalDate.parse(on), weight, length, head, notes)

    private fun create(form: GrowthForm, birthDate: LocalDate? = birth) =
        GrowthMeasurement.create(GrowthMeasurementId.random(), PersonId.random(), form, birthDate, today)

    private fun GrowthResult.ok(): GrowthMeasurement = (this as? GrowthResult.Valid)?.measurement ?: fail("refusée : $this")

    private fun GrowthResult.field(): String = (this as? GrowthResult.Invalid)?.problem?.field ?: fail("acceptée : $this")

    @Test
    fun `une mesure valide garde ses valeurs, la note est nettoyee`() {
        val m = create(form(notes = "  pesée chez le médecin\r\nhabillée  ")).ok()
        assertEquals(4_850 to 560, m.weightG to m.lengthMm)
        assertNull(m.headCircumferenceMm)
        assertEquals("pesée chez le médecin\nhabillée", m.notes)
        assertNull(create(form(notes = "   ")).ok().notes)
    }

    @Test
    fun `le jour de la naissance et aujourd'hui sont permis`() {
        create(form(on = "2026-01-12")).ok()
        create(form(on = "2026-03-29")).ok()
    }

    @Test
    fun `refus - avant la naissance, dans le futur, enfant a venir`() {
        assertEquals("measuredOn", create(form(on = "2026-01-11")).field())
        assertEquals("measuredOn", create(form(on = "2026-03-30")).field())
        assertEquals("measuredOn", create(form(), birthDate = null).field())
    }

    @Test
    fun `refus - aucune valeur, valeurs hors des plages plausibles`() {
        assertEquals("weightG", create(form(weight = null, length = null, head = null)).field())
        assertEquals("weightG", create(form(weight = 199)).field())
        assertEquals("weightG", create(form(weight = 60_001)).field())
        assertEquals("lengthMm", create(form(length = 149)).field())
        assertEquals("headCircumferenceMm", create(form(head = 701)).field())
        create(form(weight = null, length = null, head = 380)).ok()
    }

    @Test
    fun `refus - note trop longue ou avec un caractere de controle`() {
        create(form(notes = "é".repeat(GrowthMeasurement.NOTES_MAX))).ok()
        assertEquals("notes", create(form(notes = "x".repeat(GrowthMeasurement.NOTES_MAX + 1))).field())
        assertEquals("notes", create(form(notes = "a\u0000b")).field())
        assertEquals("a b", create(form(notes = "a\tb")).ok().notes)
    }

    @Test
    fun `corriger remplace tout le formulaire et garde l'enfant`() {
        val m = create(form(head = 380)).ok()
        val edited = m.edit(form(weight = 5_000, length = null, head = null), birth, today).ok()
        assertEquals(Triple(5_000, null, null), Triple(edited.weightG, edited.lengthMm, edited.headCircumferenceMm))
        assertEquals(m.id to m.personId, edited.id to edited.personId)
        assertEquals("measuredOn", m.edit(form(on = "2026-04-01"), birth, today).field())
    }

    @Test
    fun `naissance corrigee apres coup - la mesure reste corrigeable tant que son jour ne change pas`() {
        val m = create(form(on = "2026-01-12")).ok()
        val laterBirth = LocalDate.parse("2026-01-20")
        assertEquals(5_000, m.edit(form(on = "2026-01-12", weight = 5_000), laterBirth, today).ok().weightG)
        assertEquals("measuredOn", m.edit(form(on = "2026-01-13"), laterBirth, today).field())
    }

    @Test
    fun `toString ne montre jamais la note`() {
        val m = create(form(notes = "secret")).ok()
        assertEquals(false, m.toString().contains("secret"))
        assertEquals(false, form(notes = "secret").toString().contains("secret"))
    }
}
