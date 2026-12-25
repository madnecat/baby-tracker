package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.journal.lane.HourAxis
import fr.candelaresi.serelina.ui.journal.lane.drawDiamond
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.units.LocalUnits
import fr.candelaresi.serelina.ui.units.Units
import kotlin.time.Instant
import kotlinx.datetime.plus

private val TextSpace = 28.dp

/** Une demi-ligne de texte : la plus haute et la plus basse graduation s'écrivent en face de leur trait. */
private val Edge = 8.dp

/** Les 48 dernières heures : les températures reliées, et un losange en bas par prise de médicament. Aucun seuil : c'est au médecin de juger. */
@Composable
internal fun TemperatureChart(marks: List<TemperatureMark>, now: Instant, height: Dp, modifier: Modifier = Modifier, touch: ChartTouch? = null) {
    val metric = LocalUnits.current == Units.Metric
    val scale = remember(marks, now, metric) { TemperatureScale(marks, now, metric) }
    val touched = touch?.shown?.let(marks::getOrNull)
    val gestures = if (touch == null) Modifier else Modifier.chartTouch(touch) { x, y -> marks.nearest(scale, x, y) }
    Column(modifier, Arrangement.spacedBy(Space.xs)) {
        Box(Modifier.fillMaxWidth()) {
            Levels(scale, Modifier.fillMaxWidth().height(height))
            Box(Modifier.padding(start = TextSpace)) {
                WithBubble(touched?.let { bubbleOf(it) }, touched?.let { columnAround(scale.x(it)) }) {
                    Marks(marks, scale, touched, Modifier.fillMaxWidth().height(height).then(gestures))
                }
            }
        }
        HourAxis(hoursOf(now - TemperaturePeriod, now), Modifier.padding(start = TextSpace))
    }
}

@Composable
private fun Levels(scale: TemperatureScale, modifier: Modifier) {
    val texts = rememberPlotText()
    val line = Serelina.colors.line
    Canvas(modifier) {
        val plot = Plot(size, 0f..1f, scale.range, left = TextSpace.toPx(), edge = Edge.toPx())
        for (level in scale.lowest..scale.highest step scale.step) drawLevel(plot, level.toFloat(), "${level / 10}", texts, line)
    }
}

@Composable
private fun Marks(marks: List<TemperatureMark>, scale: TemperatureScale, touched: TemperatureMark?, modifier: Modifier) {
    val color = Serelina.colors.data.other
    val background = Serelina.surface.background
    Canvas(modifier) {
        val plot = Plot(size, 0f..1f, scale.range, edge = Edge.toPx())
        val measured = marks.filter { it.tenthsC != null }
        val points = measured.map { plot.at(scale.x(it), scale.shown(it.tenthsC!!).toFloat()) }
        drawMeasures(points, color, background, measured.indexOf(touched).takeIf { it >= 0 })
        marks.filter { it.dose != null }.forEach { dose ->
            drawDiamond(color, Offset(plot.x(scale.x(dose)), size.height - Edge.toPx()), if (dose == touched) 5.dp else 3.5.dp)
        }
    }
}
