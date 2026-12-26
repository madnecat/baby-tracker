package fr.candelaresi.serelina.ui.trends.chart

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
 * textes de chaque côté, en pixels. [edge] : celle d'une demi-ligne de texte, en haut et en bas.
 */
internal class Plot(
    private val size: Size,
    private val xs: ClosedFloatingPointRange<Float>,
    private val ys: ClosedFloatingPointRange<Float>,
    val left: Float = 0f,
    right: Float = 0f,
    private val edge: Float = 0f,
) {
    val end = size.width - right
    private val width = end - left

    fun x(value: Float) = left + (value - xs.start) / (xs.endInclusive - xs.start) * width

    fun y(value: Float) = edge + (size.height - 2 * edge) * (1 - (value - ys.start) / (ys.endInclusive - ys.start))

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

/** Un filet à cette hauteur, de [from] à [to], et sa valeur à gauche. */
internal fun DrawScope.drawLevel(plot: Plot, value: Float, text: String, texts: PlotText, line: Color, from: Float = plot.left, to: Float = plot.end) {
    val y = plot.y(value)
    drawLine(line, Offset(from, y), Offset(to, y), Sizes.hairline.toPx())
    val label = texts.measurer.measure(text, texts.style)
    drawText(label, topLeft = Offset(0f, (y - label.size.height / 2).coerceIn(0f, size.height - label.size.height)))
}

/** Des tirets de [length]. */
internal fun DrawScope.dashes(length: Dp = 4.dp) = PathEffect.dashPathEffect(floatArrayOf(length.toPx(), 4.dp.toPx()))

/** Une ligne qui relie des points. [smooth] : sans angles, pour une courbe de référence ; entre deux mesures, on ne sait rien : un trait droit. */
internal fun DrawScope.drawCurve(points: List<Offset>, color: Color, width: Dp, smooth: Boolean = false, dashed: Boolean = false) {
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        if (smooth) smoothTo(points) else points.drop(1).forEach { lineTo(it.x, it.y) }
    }
    drawPath(path, color, style = Stroke(width.toPx(), join = StrokeJoin.Round, pathEffect = if (dashed) dashes() else null))
}

/** Passe par tous les [points] sans jamais dépasser entre deux : la pente à chacun est la moyenne de ses deux côtés, nulle à un sommet. */
private fun Path.smoothTo(points: List<Offset>) {
    val slopes = points.zipWithNext { a, b -> (b.y - a.y) / (b.x - a.x) }
    fun slopeAt(index: Int): Float {
        val before = slopes.getOrNull(index - 1) ?: return slopes.first()
        val after = slopes.getOrNull(index) ?: return slopes.last()
        // La moyenne harmonique : jamais plus raide que ce que la courbe permet.
        return if (before * after <= 0) 0f else 2 * before * after / (before + after)
    }
    points.zipWithNext().forEachIndexed { index, (a, b) ->
        val third = (b.x - a.x) / 3
        cubicTo(a.x + third, a.y + third * slopeAt(index), b.x - third, b.y - third * slopeAt(index + 1), b.x, b.y)
    }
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
