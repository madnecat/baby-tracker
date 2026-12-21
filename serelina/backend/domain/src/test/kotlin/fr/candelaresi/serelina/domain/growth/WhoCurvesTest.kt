package fr.candelaresi.serelina.domain.growth

import fr.candelaresi.serelina.domain.person.GrowthReference
import fr.candelaresi.serelina.domain.person.Sex
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WhoCurvesTest {
    @Test
    fun `la reference vient du sexe, ou du choix si le sexe n'est pas precise`() {
        assertEquals(GrowthReference.FEMALE, WhoCurves.referenceFor(Sex.FEMALE, GrowthReference.MALE))
        assertEquals(GrowthReference.MALE, WhoCurves.referenceFor(Sex.MALE, null))
        assertEquals(GrowthReference.MALE, WhoCurves.referenceFor(Sex.UNSPECIFIED, GrowthReference.MALE))
        assertNull(WhoCurves.referenceFor(Sex.UNSPECIFIED, null))
    }

    @Test
    fun `valeurs des centiles, comme la 0_20 (methode LMS de l'OMS)`() {
        // Garçon à la naissance : 3e centile 2,5 kg, médiane 3,35 kg, 97e 4,35 kg (tables OMS).
        val birth = WhoCurves.curve(GrowthIndicator.WEIGHT, GrowthReference.MALE, untilMonth = 0).single()
        assertEquals(0, birth.ageMonths)
        assertEquals(listOf(2_507, 3_346, 4_350), listOf(birth.values[0], birth.values[2], birth.values[4]))
        // Fille à 24 mois : taille 80,3 / 86,4 / 92,5 cm.
        val length = WhoCurves.curve(GrowthIndicator.LENGTH, GrowthReference.FEMALE, untilMonth = 24).last()
        assertEquals(24, length.ageMonths)
        assertEquals(listOf(803, 864, 925), listOf(length.values[0], length.values[2], length.values[4]))
        assertEquals(WhoCurves.PERCENTILES.size, length.values.size)
    }

    @Test
    fun `les courbes vont de la naissance au mois demande, bornees aux tables`() {
        assertEquals((0..4).toList(), WhoCurves.curve(GrowthIndicator.HEAD_CIRCUMFERENCE, GrowthReference.FEMALE, 4).map { it.ageMonths })
        assertEquals(60, WhoCurves.curve(GrowthIndicator.WEIGHT, GrowthReference.FEMALE, 100).last().ageMonths)
        assertEquals(24, WhoCurves.curve(GrowthIndicator.LENGTH, GrowthReference.MALE, 100).last().ageMonths)
        for (indicator in GrowthIndicator.entries) {
            for (point in WhoCurves.curve(indicator, GrowthReference.MALE, 60)) {
                assertTrue(point.values.zipWithNext().all { (a, b) -> a < b }, "centiles croissants")
            }
        }
    }

    @Test
    fun `jusqu'a l'age de l'enfant plus un mois`() {
        val birth = LocalDate.parse("2026-01-12")
        assertEquals(1, WhoCurves.untilMonthFor(birth, birth))
        assertEquals(3, WhoCurves.untilMonthFor(birth, LocalDate.parse("2026-03-29")))
        assertEquals(4, WhoCurves.untilMonthFor(birth, LocalDate.parse("2026-04-12")))
    }
}
