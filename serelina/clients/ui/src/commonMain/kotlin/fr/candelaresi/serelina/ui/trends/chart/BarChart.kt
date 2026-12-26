package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.ceil

/** Une série de barres, posée sur les précédentes. [outlined] : en contour, comme les siestes sur la nuit. */
@Immutable
internal class BarLayer(val values: List<Long?>, val color: Color, val outlined: Boolean = false)

/** Ce que dessine un graphique à barres. [average] : le trait en pointillés. */
@Immutable
internal class BarChart(val layers: List<BarLayer>, val average: Double?, val scale: BarScale) {
    val count = layers.first().values.size

    /** La valeur tout en haut du dessin. Il part de zéro : deux fois plus haut, c'est deux fois plus. */
    val top: Long = scale.topFor(maxOf(average ?: 0.0, List(count) { day -> layers.sumOf { it.values[day] ?: 0L } }.max().toDouble()))
}

/** Les hauteurs rondes d'un graphique, de la plus fine à la plus large : le trait du milieu tombe toujours juste. */
internal enum class BarScale(private vararg val steps: Long) {
    /** En minutes : 10 min, 30 min, 1 h, 2 h, 4 h. */
    Minutes(10, 30, 60, 120, 240),
    Counts(2, 4, 10),
    Millilitres(50, 100, 200, 400),
    ;

    /** Un peu d'air au-dessus de [highest], en cinq pas au plus. */
    fun topFor(highest: Double): Long {
        val wanted = highest * AIR
        val step = steps.find { it * MAX_STEPS >= wanted } ?: steps.last()
        return maxOf(step, ceil(wanted / step).toLong() * step)
    }

    private companion object {
        const val AIR = 1.05
        const val MAX_STEPS = 5
    }
}
