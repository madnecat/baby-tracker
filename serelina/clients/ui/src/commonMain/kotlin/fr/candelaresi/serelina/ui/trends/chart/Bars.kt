package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes

/** Entre deux parties d'une même barre : des tétées et des biberons ne se touchent jamais. */
private val StackGap = 2.dp

/** Entre deux barres : moins il y a de place, plus elles se serrent. */
private fun gapFor(count: Int) = if (count <= 7) 4.dp else if (count <= 31) 2.dp else 1.dp

/** Les barres, leurs filets et la moyenne en pointillés (planches H4.1 et H4.4). [highlighted] : le jour touché, sous un voile. */
@Composable
internal fun Bars(chart: BarChart, height: Dp, modifier: Modifier = Modifier, highlighted: Int? = null) {
    val colors = Serelina.colors
    Canvas(modifier.fillMaxWidth().height(height)) {
        val hairline = Sizes.hairline.toPx()
        listOf(0f, size.height / 2).forEach { drawRect(colors.line, Offset(0f, it), Size(size.width, hairline)) }
        val step = size.width / chart.count
        repeat(chart.count) { drawDay(chart, it, step, gapFor(chart.count).toPx()) }
        drawRect(colors.text3, Offset(0f, size.height - hairline), Size(size.width, hairline))
        if (highlighted != null) drawRect(colors.selected, Offset(highlighted * step, 0f), Size(step, size.height))
        chart.average?.let { average ->
            val y = size.height * (1 - average.toFloat() / chart.top)
            val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
            drawLine(colors.text2, Offset(0f, y), Offset(size.width, y), Sizes.buttonLine.toPx(), pathEffect = dashes)
        }
    }
}

private fun DrawScope.drawDay(chart: BarChart, day: Int, step: Float, gap: Float) {
    val parts = chart.layers.mapNotNull { layer -> layer.values[day]?.takeIf { it > 0 }?.let { layer to it } }
    var bottom = size.height
    parts.forEachIndexed { index, (layer, value) ->
        val last = index == parts.lastIndex
        val height = size.height * value / chart.top
        val top = bottom - height
        // L'écart se prend sur la partie du dessus : la hauteur totale reste juste.
        val space = if (index > 0) StackGap.toPx().coerceAtMost(height / 2) else 0f
        drawBar(layer, Rect(day * step + gap / 2, top, (day + 1) * step - gap / 2, bottom - space), rounded = last || layer.outlined)
        bottom = top
    }
}

private fun DrawScope.drawBar(layer: BarLayer, bounds: Rect, rounded: Boolean) {
    val radius = CornerRadius(minOf(4.dp.toPx(), bounds.width / 2, bounds.height))
    if (!layer.outlined) {
        val top = if (rounded) radius else CornerRadius.Zero
        drawPath(Path().apply { addRoundRect(RoundRect(bounds, topLeft = top, topRight = top)) }, layer.color)
        return
    }
    // Trop fine pour un contour : un trait plein plus léger.
    val line = Sizes.buttonLine.toPx()
    if (bounds.width < 4 * line || bounds.height < 2 * line) return drawRect(layer.color.copy(alpha = THIN_ALPHA), bounds.topLeft, bounds.size)
    drawRoundRect(layer.color, bounds.topLeft + Offset(line / 2, line / 2), Size(bounds.width - line, bounds.height - line), radius, Stroke(line))
}

private const val THIN_ALPHA = 0.45f
