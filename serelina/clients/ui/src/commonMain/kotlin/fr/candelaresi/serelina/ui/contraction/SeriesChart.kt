package fr.candelaresi.serelina.ui.contraction

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.ContractionSeriesDetailResponse
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.contractions_legend_gap
import fr.candelaresi.serelina.ui.resources.contractions_legend_intensity
import fr.candelaresi.serelina.ui.resources.contractions_legend_length
import fr.candelaresi.serelina.ui.resources.contractions_since
import fr.candelaresi.serelina.ui.resources.duration_minutes
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.trends.chart.Plot
import fr.candelaresi.serelina.ui.trends.chart.drawCurve
import fr.candelaresi.serelina.ui.trends.chart.drawLevel
import fr.candelaresi.serelina.ui.trends.chart.rememberPlotText
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

private val GapsHeight = 120.dp
private val LengthsHeight = 44.dp
private val BarWidth = 5.dp

/** Une demi-ligne de texte, en haut et en bas de la courbe : ses graduations s'écrivent en face de leur trait. */
private val Edge = 8.dp

/** Un gros point ne sort pas du graphique. */
private val Reach = 7.dp

/**
 * Le graphique d'une série (planche H8.5) : l'écart en courbe, la durée en barres. Aucun seuil. Sans deux écarts, il n'y a pas de
 * courbe à montrer. [onOpen] : sur Aujourd'hui en large (planche 36.4), avec son titre, le résumé à la place de la légende, et un appui
 * qui mène à la vue.
 */
@Composable
internal fun SeriesChartCard(series: ContractionSeriesDetailResponse, now: Instant, onOpen: (() -> Unit)? = null) {
    if (series.contractions.count { it.gapSeconds != null } < 2) return
    Card(Modifier.fillMaxWidth(), onOpen) {
        if (onOpen != null) CardHeader(stringResource(Res.string.contractions_since, listTime(series.summary.start))) { CardLink() }
        SeriesChart(series, now, Modifier.fillMaxWidth())
        Spacer(Modifier.height(Space.xs))
        if (onOpen != null) CardLabel(summaryText(series.summary)) else SeriesLegend(intensities = series.contractions.any { it.intensity != null })
    }
}

@Composable
private fun SeriesChart(series: ContractionSeriesDetailResponse, now: Instant, modifier: Modifier) {
    val contractions = series.contractions
    val from = series.summary.start
    val to = maxOf(series.summary.end ?: now, contractions.last().start, from + 1.minutes)
    val scale = remember(contractions) { GapScale(contractions.maxOf { it.gapSeconds ?: 0 }.seconds) }
    val texts = rememberPlotText()
    val levels = scale.levels.map { it to if (it < 2.hours) stringResource(Res.string.duration_minutes, it.inWholeMinutes) else durationText(it) }
    val hours = hoursBetween(from, to).map { it to listTime(it) }
    val colors = Serelina.colors
    val background = Serelina.surface.background
    val line = with(LocalDensity.current) { texts.measurer.measure("0", texts.style).size.height.toDp() }
    Canvas(modifier.height(GapsHeight + LengthsHeight + Space.xs + line)) {
        val left = levels.maxOf { (_, text) -> texts.measurer.measure(text, texts.style).size.width } + Space.s.toPx() + Reach.toPx()
        val plot = Plot(Size(size.width, GapsHeight.toPx()), 0f..1f, 0f..1f, left, Reach.toPx(), Edge.toPx())
        fun x(time: Instant) = plot.x(((time - from) / (to - from)).toFloat())

        for ((level, text) in levels) {
            drawLevel(plot, (level / scale.top).toFloat(), text, texts, colors.line, from = left - Reach.toPx(), to = size.width)
        }
        drawGaps(contractions.mapNotNull { one -> one.gapSeconds?.let { Offset(x(one.start), plot.y((it.seconds / scale.top).toFloat())) to one.intensity } }, colors.data.other, background)
        val base = GapsHeight.toPx() + LengthsHeight.toPx()
        drawLine(colors.text3, Offset(left - Reach.toPx(), base), Offset(size.width, base), Sizes.hairline.toPx())
        drawLengths(contractions.mapNotNull { one -> one.durationSeconds?.let { x(one.start) to it } }, base, colors.text3)
        for ((hour, text) in hours) {
            val label = texts.measurer.measure(text, texts.style)
            drawText(label, topLeft = Offset((x(hour) - label.size.width / 2).coerceIn(0f, size.width - label.size.width), base + Space.xs.toPx()))
        }
    }
}

/** L'écart de chaque contraction, et son intensité. */
private fun DrawScope.drawGaps(points: List<Pair<Offset, String?>>, color: Color, background: Color) {
    drawCurve(points.map { it.first }, color, 2.dp)
    points.forEach { (point, intensity) -> drawIntensity(point, Intensity.of(intensity), color, background) }
}

/** Une barre par contraction finie, posée sur [base] : sa place, sa durée. La plus longue donne l'échelle. */
private fun DrawScope.drawLengths(bars: List<Pair<Float, Long>>, base: Float, color: Color) {
    val longest = (bars.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    bars.forEach { (x, seconds) ->
        val height = seconds.toFloat() / longest * (LengthsHeight - Space.s).toPx()
        drawRoundRect(color, Offset(x - BarWidth.toPx() / 2, base - height), Size(BarWidth.toPx(), height), CornerRadius(2.dp.toPx()))
    }
}

/** Plus forte, plus gros. Pas dite : un petit anneau, pour ne rien laisser croire. */
private fun DrawScope.drawIntensity(point: Offset, intensity: Intensity?, color: Color, background: Color) {
    val radius = when (intensity) {
        Intensity.Strong -> 6.5.dp
        Intensity.Moderate -> 4.5.dp
        Intensity.Mild, null -> 3.dp
    }
    drawCircle(background, (radius + 1.5.dp).toPx(), point)
    if (intensity == null) drawCircle(color, radius.toPx(), point, style = Stroke(1.5.dp.toPx())) else drawCircle(color, radius.toPx(), point)
}

@Composable
private fun SeriesLegend(intensities: Boolean) = Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
    val color = Serelina.colors.data.other
    val pale = Serelina.colors.text3
    LegendLine(stringResource(Res.string.contractions_legend_gap)) { drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx()) }
    if (intensities) LegendLine(stringResource(Res.string.contractions_legend_intensity)) { drawCircle(color, 5.dp.toPx(), center) }
    LegendLine(stringResource(Res.string.contractions_legend_length)) {
        drawRoundRect(pale, Offset(center.x - BarWidth.toPx() / 2, 0f), Size(BarWidth.toPx(), size.height), CornerRadius(2.dp.toPx()))
    }
}

@Composable
private fun LegendLine(text: String, mark: DrawScope.() -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
    Canvas(Modifier.size(18.dp, 12.dp)) { mark() }
    Text(text, color = Serelina.colors.text2, style = Serelina.type.caption)
}
