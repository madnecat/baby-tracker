package fr.candelaresi.serelina.ui.growth.chart

import fr.candelaresi.serelina.contract.GrowthCurvePoint
import fr.candelaresi.serelina.contract.GrowthCurvesResponse
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.ui.growth.MeasureKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GrowthScaleTest {
    private fun growth(months: Int?, vararg measurements: GrowthMeasurementResponse): GrowthResponse {
        val curve = months?.let { last -> List(last + 1) { GrowthCurvePoint(it, listOf(2500 + it * 700, 4200 + it * 900)) } }
        return GrowthResponse("2026-09-14", "female", listOf(3, 97), curve?.let { GrowthCurvesResponse(it, it, it) }, measurements.toList())
    }

    private fun weight(g: Int, days: Int) = GrowthMeasurementResponse("m$days", "lea", "2026-12-20", days, g)

    @Test
    fun le_dessin_s_arrete_avec_les_courbes() = assertEquals(4f, GrowthScale.of(MeasureKind.Weight, growth(4), 3.4f).months)

    @Test
    fun apres_la_fin_des_courbes_le_dessin_suit_l_age() = assertEquals(31f, GrowthScale.of(MeasureKind.Length, growth(24), 30f).months)

    @Test
    fun toutes_les_mesures_tiennent_dans_le_dessin() {
        val scale = GrowthScale.of(MeasureKind.Weight, growth(3, weight(9000, 60)), 2.5f)
        assertTrue(9000f in scale.values && 2500f in scale.values)
    }

    @Test
    fun une_seule_mesure_sans_courbe_reste_au_milieu() {
        val values = GrowthScale.of(MeasureKind.Weight, growth(null, weight(5000, 60)), 2f).values
        assertEquals(5000f, (values.start + values.endInclusive) / 2)
    }

    @Test
    fun les_graduations_prennent_le_pas_le_plus_fin_qui_tient() {
        assertEquals(listOf(3, 4, 5, 6, 7), GrowthScale.levels(2.4f..7.3f, listOf(1, 2, 5), most = 6))
        assertEquals(listOf(4, 6, 8, 10), GrowthScale.levels(2.4f..11f, listOf(1, 2, 5), most = 6))
    }
}
