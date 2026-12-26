package fr.candelaresi.serelina.ui.growth.chart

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.ui.growth.MeasureKind
import fr.candelaresi.serelina.ui.growth.ageMonths
import fr.candelaresi.serelina.ui.growth.date
import fr.candelaresi.serelina.ui.growth.measureDay
import fr.candelaresi.serelina.ui.growth.measureText
import fr.candelaresi.serelina.ui.journal.lane.AxisHour
import fr.candelaresi.serelina.ui.journal.lane.HourAxis
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.age_months
import fr.candelaresi.serelina.ui.resources.age_years
import fr.candelaresi.serelina.ui.resources.growth_birth
import fr.candelaresi.serelina.ui.resources.growth_chart_spoken
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.trends.chart.BubbleText
import fr.candelaresi.serelina.ui.trends.chart.Plot
import fr.candelaresi.serelina.ui.trends.chart.WithBubble
import fr.candelaresi.serelina.ui.trends.chart.chartSemantics
import fr.candelaresi.serelina.ui.trends.chart.chartTouch
import fr.candelaresi.serelina.ui.trends.chart.columnAround
import fr.candelaresi.serelina.ui.trends.chart.dashes
import fr.candelaresi.serelina.ui.trends.chart.drawCurve
import fr.candelaresi.serelina.ui.trends.chart.drawLevel
import fr.candelaresi.serelina.ui.trends.chart.drawMeasures
import fr.candelaresi.serelina.ui.trends.chart.rememberChartTouch
import fr.candelaresi.serelina.ui.trends.chart.rememberPlotText
import fr.candelaresi.serelina.ui.units.G_PER_POUND
import fr.candelaresi.serelina.ui.units.LocalUnits
import fr.candelaresi.serelina.ui.units.MM_PER_INCH
import fr.candelaresi.serelina.ui.units.Units
import kotlin.math.abs
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** La place des valeurs à gauche, et des centiles à droite. */
private val LeftSpace = 28.dp
private val RightSpace = 24.dp
private const val MAX_LEVELS = 6
private const val MAX_AGES = 5

/** Les graduations possibles, dans l'unité affichée : kg ou livres, cm ou pouces. */
private val WeightSteps = listOf(1, 2, 5, 10, 20)
private val LengthSteps = listOf(1, 2, 5, 10, 20, 50)

/**
 * Les mesures d'un enfant sur les courbes de l'OMS (planches H4.6, H4.11 et H10.4). Ni centile de la mesure, ni verdict.
 * Toucher un point dit sa valeur et son jour. [small] : dans une carte, moins de chiffres pour qu'ils ne se touchent pas.
 */
@Composable
internal fun GrowthChart(kind: MeasureKind, growth: GrowthResponse, ageMonths: Float, height: Dp, small: Boolean = false) {
    val scale = remember(kind, growth, ageMonths) { GrowthScale.of(kind, growth, ageMonths) }
    val measured = remember(kind, growth) { growth.measurements.filter { kind.of(it) != null } }
    val touch = rememberChartTouch(kind)
    val touched = touch.shown?.let(measured::getOrNull)
    val described = (touched ?: measured.lastOrNull())?.let { BubbleText(measureText(kind, kind.of(it)!!), measureDay(it.date)) }
    val spoken = stringResource(Res.string.growth_chart_spoken, stringResource(kind.label))
    Column(Modifier.chartSemantics(touch, measured.size, spoken, described), Arrangement.spacedBy(Space.xs)) {
        Box {
            Curves(kind, growth, scale, small, Modifier.fillMaxWidth().height(height))
            Box(Modifier.padding(start = LeftSpace, end = RightSpace)) {
                WithBubble(described.takeIf { touched != null }, touched?.let { columnAround(it.ageMonths / scale.months) }, above = small) {
                    Measures(kind, measured, scale, touch.shown, Modifier.fillMaxWidth().height(height).chartTouch(touch) { place, _ ->
                        measured.indices.minByOrNull { abs(measured[it].ageMonths / scale.months - place) }
                    })
                }
            }
        }
        HourAxis(agesOf(scale.months), Modifier.padding(start = LeftSpace, end = RightSpace), overhang = RightSpace)
    }
}

@Composable
private fun Curves(kind: MeasureKind, growth: GrowthResponse, scale: GrowthScale, small: Boolean, modifier: Modifier) {
    val colors = Serelina.colors
    val texts = rememberPlotText()
    val unit = unitOf(kind)
    val curve = growth.curves?.let { kind.of(it) }.orEmpty()
    Canvas(modifier) {
        val plot = Plot(size, 0f..scale.months, scale.values, LeftSpace.toPx(), RightSpace.toPx())
        val steps = if (kind == MeasureKind.Weight) WeightSteps else LengthSteps
        val levels = GrowthScale.levels(scale.values.start / unit..scale.values.endInclusive / unit, steps, if (small) MAX_LEVELS / 2 else MAX_LEVELS)
        // Avec les courbes, les filets se confondraient avec elles.
        levels.forEach { drawLevel(plot, it * unit, "$it", texts, if (curve.isEmpty()) colors.line else Color.Transparent) }
        growth.percentiles.forEachIndexed { index, percentile ->
            val points = curve.mapNotNull { point -> point.values.getOrNull(index)?.let { plot.at(point.ageMonths.toFloat(), it.toFloat()) } }
            val median = percentile == MeasureKind.MEDIAN
            if (median) drawCurve(points, colors.text3, 1.5.dp, smooth = true, dashed = true) else drawCurve(points, colors.line, 1.25.dp, smooth = true)
            // Les deux bords et le milieu suffisent.
            if (!small || median || index == 0 || index == growth.percentiles.lastIndex) points.lastOrNull()?.let { end ->
                val label = texts.measurer.measure("$percentile", texts.style)
                drawText(label, topLeft = Offset(end.x + 6.dp.toPx(), end.y - label.size.height / 2))
            }
        }
        if (curve.isNotEmpty() && scale.months > kind.curveEnd) {
            val x = plot.x(kind.curveEnd.toFloat())
            drawLine(colors.text3, Offset(x, 0f), Offset(x, size.height), Sizes.buttonLine.toPx(), pathEffect = dashes(2.dp))
        }
    }
}

@Composable
private fun Measures(kind: MeasureKind, measured: List<GrowthMeasurementResponse>, scale: GrowthScale, highlighted: Int?, modifier: Modifier) {
    val color = Serelina.colors.text
    val background = Serelina.surface.background
    Canvas(modifier) {
        val plot = Plot(size, 0f..scale.months, scale.values, 0f, 0f)
        drawMeasures(measured.map { plot.at(it.ageMonths, kind.of(it)!!.toFloat()) }, color, background, highlighted)
    }
}

/** Ce que vaut une graduation, en grammes ou en millimètres. */
@Composable
private fun unitOf(kind: MeasureKind): Float {
    val metric = LocalUnits.current == Units.Metric
    return if (kind == MeasureKind.Weight) (if (metric) 1000f else G_PER_POUND.toFloat()) else if (metric) 10f else MM_PER_INCH.toFloat()
}

/** « naissance, 1 mois, 2, 3 » pour un nourrisson ; « 0, 6 mois, 1 an, 2 ans » ensuite. */
@Composable
private fun agesOf(months: Float): List<AxisHour> {
    val ages = GrowthScale.levels(0f..months, GrowthScale.MonthSteps, MAX_AGES + 1)
    return ages.mapIndexed { index, age ->
        val text = when {
            age == 0 -> stringResource(Res.string.growth_birth)
            age % 12 == 0 -> pluralStringResource(Res.plurals.age_years, age / 12, age / 12)
            index == 1 || ages[1] >= 6 -> pluralStringResource(Res.plurals.age_months, age, age)
            else -> "$age"
        }
        AxisHour(text, age / months)
    }
}
