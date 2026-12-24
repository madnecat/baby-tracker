package fr.candelaresi.serelina.ui.journal.period

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.hatch
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.journal.day.DaySpan
import fr.candelaresi.serelina.ui.theme.DataColors
import fr.candelaresi.serelina.ui.theme.Sizes
import kotlin.time.Instant

// Un jour debout, minuit en haut (planche H3.3) : les mêmes couleurs que les frises couchées.

/** Une saisie plus courte ne se verrait pas. */
private val MinHeight = 2.dp

/** Ce qui dure. Un repas n'est qu'un trait : il est avec les points ([drawDot]). */
internal fun DrawScope.drawColumnMarks(column: WeekColumn, span: DaySpan, now: Instant, data: DataColors) {
    // Le sommeil d'abord : le reste se pose dessus.
    column.marks.sortedByDescending { it.kind == EventKind.Sleep }.forEach { mark ->
        val top = span.at(mark.from) * size.height
        val height = (span.at(mark.end(now)) * size.height - top).coerceAtLeast(MinHeight.toPx())
        val side = 3.dp.toPx()
        when (mark.kind) {
            EventKind.Sleep -> drawRoundRect(data.sleep, Offset(side, top), Size(size.width - 2 * side, height), CornerRadius(3.dp.toPx()))
            // Au bord, pour laisser voir un sommeil en poussette.
            EventKind.Outing -> hatch(data.outing, Offset(size.width - 6.dp.toPx(), top), Size(5.dp.toPx(), height))
            EventKind.TummyTime, EventKind.Contraction -> drawRoundRect(data.other, Offset(size.width * 0.3f, top), Size(size.width * 0.4f, height), CornerRadius(2.dp.toPx()))
            EventKind.Breastfeeding, EventKind.Bottle -> line(top, if (mark.kind == EventKind.Bottle) data.bottle else data.feeding)
            else -> Unit
        }
    }
}

internal fun DrawScope.drawColumnFrame(color: Color) {
    val line = Sizes.hairline.toPx()
    drawRoundRect(color, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius(6.dp.toPx()), Stroke(line))
}

/** Une saisie instantanée ; plusieurs trop proches se réunissent en une pastille, avec la couleur de chacune. */
internal fun DrawScope.drawDot(dot: Dot, span: DaySpan, data: DataColors, fill: Color, outline: Color) {
    val y = span.at(dot.at) * size.height
    val single = dot.kinds.singleOrNull()
    if (single != null) return drawSign(single, Offset(center.x, y), data)
    val height = 11.dp.toPx()
    val gap = 7.dp.toPx()
    val width = (gap * (dot.kinds.size - 1) + 13.dp.toPx()).coerceAtMost(size.width - 2.dp.toPx())
    val top = (y - height / 2).coerceIn(0f, size.height - height)
    val corner = CornerRadius(height / 2)
    drawRoundRect(fill, Offset(center.x - width / 2, top), Size(width, height), corner)
    drawRoundRect(outline, Offset(center.x - width / 2, top), Size(width, height), corner, Stroke(Sizes.hairline.toPx()))
    dot.kinds.forEachIndexed { index, kind ->
        val x = center.x + gap * (index - (dot.kinds.size - 1) / 2f)
        drawCircle(colorOf(kind, data), 2.5.dp.toPx(), Offset(x, top + height / 2))
    }
}

private fun DrawScope.drawSign(kind: EventKind, at: Offset, data: DataColors) = when (kind) {
    EventKind.Breastfeeding, EventKind.Bottle -> line(at.y, colorOf(kind, data))
    EventKind.Medication, EventKind.Temperature -> rotate(45f, at) { 2.5.dp.toPx().let { drawRect(data.other, at - Offset(it, it), Size(it * 2, it * 2)) } }
    else -> drawCircle(colorOf(kind, data), 3.dp.toPx(), at)
}

private fun DrawScope.line(y: Float, color: Color) {
    val side = 6.dp.toPx()
    val height = 2.dp.toPx()
    drawRoundRect(color, Offset(side, y - height / 2), Size(size.width - 2 * side, height), CornerRadius(height / 2))
}

private fun colorOf(kind: EventKind, data: DataColors) = when (kind) {
    EventKind.Sleep -> data.sleep
    EventKind.Breastfeeding -> data.feeding
    EventKind.Bottle -> data.bottle
    EventKind.Diaper -> data.diaper
    EventKind.Outing -> data.outing
    else -> data.other
}

/** Le trait de « maintenant », qui dépasse de la colonne. */
internal fun DrawScope.drawColumnNow(y: Float, color: Color) {
    val overflow = 2.dp.toPx()
    drawRoundRect(color, Offset(-overflow, y - 1.dp.toPx()), Size(size.width + 2 * overflow, 2.dp.toPx()), CornerRadius(1.dp.toPx()))
}
