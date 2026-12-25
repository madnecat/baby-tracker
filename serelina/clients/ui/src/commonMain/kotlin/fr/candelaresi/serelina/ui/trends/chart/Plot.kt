package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes

/**
 * Où tombent les valeurs d'une courbe dans son dessin. [xs], [ys] : les valeurs aux bords. [left], [right] : la place des
 * textes de chaque côté, en pixels.
 */
internal class Plot(private val size: Size, private val xs: ClosedFloatingPointRange<Float>, private val ys: ClosedFloatingPointRange<Float>, val left: Float, right: Float) {
    val end = size.width - right
    private val width = end - left

    fun x(value: Float) = left + (value - xs.start) / (xs.endInclusive - xs.start) * width

    fun y(value: Float) = size.height * (1 - (value - ys.start) / (ys.endInclusive - ys.start))

    fun at(x: Float, y: Float) = Offset(x(x), y(y))
}

/** Ce qu'il faut pour écrire dans une courbe. */
internal class PlotText(val measurer: TextMeasurer, val style: TextStyle)

@Composable
internal fun rememberPlotText(): PlotText {
    val measurer = rememberTextMeasurer()
    val style = Serelina.type.caption.copy(color = Serelina.colors.text2)
    return remember(measurer, style) { PlotText(measurer, style) }
}

/** Un filet à cette hauteur, et sa valeur à gauche. */
internal fun DrawScope.drawLevel(plot: Plot, value: Float, text: String, texts: PlotText, line: Color) {
    val y = plot.y(value)
    drawLine(line, Offset(plot.left, y), Offset(plot.end, y), Sizes.hairline.toPx())
    val label = texts.measurer.measure(text, texts.style)
    drawText(label, topLeft = Offset(0f, (y - label.size.height / 2).coerceIn(0f, size.height - label.size.height)))
}

/** Une ligne qui relie des points. */
internal fun DrawScope.drawCurve(points: List<Offset>, color: Color, width: Dp, dashed: Boolean = false) {
    if (points.size < 2) return
    val path = Path().apply {
        points.forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
    }
    val dashes = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())).takeIf { dashed }
    drawPath(path, color, style = Stroke(width.toPx(), join = StrokeJoin.Round, pathEffect = dashes))
}

/** Les mesures : un trait, et des points détachés de lui par un anneau de la couleur du fond. [highlighted] : celle qu'on touche. */
internal fun DrawScope.drawMeasures(points: List<Offset>, color: Color, background: Color, highlighted: Int? = null) {
    drawCurve(points, color, 2.dp)
    points.forEachIndexed { index, point ->
        val radius = if (index == highlighted) 7.dp else 5.dp
        drawCircle(background, (radius + 2.dp).toPx(), point)
        drawCircle(color, radius.toPx(), point)
    }
}
