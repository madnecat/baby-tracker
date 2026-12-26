package fr.candelaresi.serelina.ui.growth.chart

import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.ui.growth.MeasureKind
import fr.candelaresi.serelina.ui.growth.ageMonths
import kotlin.math.ceil
import kotlin.math.floor

/** L'étendue d'un graphique de croissance. [months] : l'âge tout à droite. [values] : le bas et le haut, en grammes ou en millimètres. */
internal class GrowthScale(val months: Float, val values: ClosedFloatingPointRange<Float>) {
    companion object {
        /** Un peu d'air au-dessus et au-dessous des courbes. */
        private const val AIR = 0.05f

        fun of(kind: MeasureKind, growth: GrowthResponse, ageMonths: Float): GrowthScale {
            val curve = growth.curves?.let { kind.of(it) }.orEmpty()
            val measured = growth.measurements.filter { kind.of(it) != null }
            // Les courbes vont un peu plus loin que l'âge. Sans elles, ou après leur fin : un mois d'avance, pour que la dernière mesure ne colle pas au bord.
            val curveEnd = curve.lastOrNull()?.ageMonths?.toFloat() ?: 0f
            val latest = maxOf(ageMonths, measured.maxOfOrNull { it.ageMonths } ?: 0f)
            val months = if (latest <= curveEnd) curveEnd else latest + 1
            val all = (curve.flatMap { it.values } + measured.mapNotNull { kind.of(it) }).ifEmpty { listOf(kind.usual.first, kind.usual.last) }
            // Une seule mesure, sans courbe : elle reste au milieu.
            val spread = maxOf(all.max() - all.min(), kind.usual.last - kind.usual.first)
            val middle = (all.max() + all.min()) / 2f
            return GrowthScale(months, (middle - spread * (0.5f + AIR)).coerceAtLeast(0f)..middle + spread * (0.5f + AIR))
        }

        /** Les graduations rondes de [range] : le pas le plus fin qui n'en donne pas plus de [most]. */
        fun levels(range: ClosedFloatingPointRange<Float>, steps: List<Int>, most: Int): List<Int> {
            fun with(step: Int) = (ceil(range.start / step).toInt()..floor(range.endInclusive / step).toInt()).map { it * step }
            return steps.map(::with).firstOrNull { it.size <= most } ?: with(steps.last())
        }

        val MonthSteps = listOf(1, 2, 3, 6, 12, 24, 48)
    }
}
