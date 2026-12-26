package fr.candelaresi.serelina.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.longDate
import fr.candelaresi.serelina.ui.trends.TrendData
import fr.candelaresi.serelina.ui.trends.TrendKind
import fr.candelaresi.serelina.ui.trends.barsOf
import fr.candelaresi.serelina.ui.trends.chart.BarChart
import fr.candelaresi.serelina.ui.trends.chart.BarScale
import fr.candelaresi.serelina.ui.trends.chart.Bars
import fr.candelaresi.serelina.ui.trends.chart.BubbleText
import fr.candelaresi.serelina.ui.trends.chart.DayAxis
import fr.candelaresi.serelina.ui.trends.chart.TemperatureChart
import fr.candelaresi.serelina.ui.trends.chart.WithBubble
import fr.candelaresi.serelina.ui.trends.chart.bubbleOf
import fr.candelaresi.serelina.ui.trends.chart.chartSemantics
import fr.candelaresi.serelina.ui.trends.chart.chartTouch
import fr.candelaresi.serelina.ui.trends.chart.rememberChartTouch
import fr.candelaresi.serelina.ui.trends.chart.temperatureMarks
import fr.candelaresi.serelina.ui.trends.dayTextOf
import fr.candelaresi.serelina.ui.units.volumeText
import kotlin.time.Duration.Companion.minutes
import org.jetbrains.compose.resources.stringResource

/** Le dessin de [data], dans la liste comme en grand : toucher un jour ou un point ouvre sa bulle. [large] : ce que valent les filets s'écrit, et la bulle a la place de se poser dedans. */
@Composable
internal fun TouchableChart(data: TrendData, height: Dp, large: Boolean = false) =
    if (data.kind == TrendKind.Temperature) TouchableTemperatures(data, height, large) else TouchableBars(data, height, large)

@Composable
private fun TouchableBars(data: TrendData, height: Dp, large: Boolean) {
    val bars = barsOf(data) ?: return
    val touch = rememberChartTouch(data.kind, data.dates.first().toString(), data.dates.size)
    val day = touch.shown?.takeIf { it in data.dates.indices }
    val described = (day ?: data.dates.lastIndex).let { BubbleText(longDate(data.dates[it], short = true), dayTextOf(data, it)) }
    val spoken = stringResource(data.kind.label)
    val left = if (large) LevelSpace else 0.dp
    Column(Modifier.chartSemantics(touch, bars.count, spoken, described), Arrangement.spacedBy(Space.xs)) {
        Box {
            if (large) Levels(bars, height)
            Box(Modifier.padding(start = left)) {
                WithBubble(described.takeIf { day != null }, day?.let { it.toFloat() / bars.count..(it + 1f) / bars.count }, above = !large, spill = left) {
                    Bars(bars, height, Modifier.chartTouch(touch) { x, _ -> (x * bars.count).toInt().coerceIn(0, bars.count - 1) }, highlighted = day)
                }
            }
        }
        DayAxis(data.dates, Modifier.padding(start = left))
    }
}

private val LevelSpace = 44.dp

/** « 16 h » en haut et « 8 h » au milieu, juste sous leur filet. */
@Composable
private fun Levels(bars: BarChart, height: Dp) = listOf(bars.top to 0.dp, bars.top / 2 to height / 2).forEach { (value, top) ->
    Text(levelText(bars.scale, value.toInt()), Modifier.padding(top = top + 2.dp), color = Serelina.colors.text2, style = Serelina.type.caption)
}

@Composable
private fun levelText(scale: BarScale, value: Int) = when (scale) {
    BarScale.Minutes -> durationText(value.minutes)
    BarScale.Counts -> "$value"
    BarScale.Millilitres -> volumeText(value)
}

@Composable
private fun TouchableTemperatures(data: TrendData, height: Dp, large: Boolean) {
    val now = currentMinute()
    val marks = remember(data, now) { temperatureMarks(data, now) }
    val touch = rememberChartTouch(data.kind)
    val described = (touch.shown?.let(marks::getOrNull) ?: marks.lastOrNull())?.let { bubbleOf(it) }
    val spoken = stringResource(data.kind.label)
    TemperatureChart(marks, now, height, Modifier.chartSemantics(touch, marks.size, spoken, described), touch, bubbleAbove = !large)
}
