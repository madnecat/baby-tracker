package fr.candelaresi.serelina.ui.journal.lane

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.hatch
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.theme.DataColors

// Une saisie sur une frise couchée (planches H3.1, H3.5, H3.6) : une couleur et une forme par type, les mêmes qu'à
// Aujourd'hui.

/** Une saisie plus courte ne se verrait pas. */
private val MinBarWidth = 2.dp

/** Le trait d'un biberon, et la plus petite barre d'une tétée. */
private val FeedWidth = 3.dp

/** Assez pour deux hachures : une sortie qui vient de commencer. */
private val MinOutingWidth = 8.dp

/** La couleur d'une saisie, la même partout dans le Journal. */
internal fun DataColors.of(kind: EventKind): Color = when (kind) {
    EventKind.Sleep -> sleep
    EventKind.Breastfeeding -> feeding
    EventKind.Bottle -> bottle
    EventKind.Diaper -> diaper
    EventKind.Outing -> outing
    EventKind.TummyTime, EventKind.Contraction, EventKind.Medication, EventKind.Temperature -> other
}

/**
 * Dessine une saisie de [from] à [to], sur toute la hauteur moins [inset]. Une tétée a sa vraie largeur ; un biberon,
 * instantané, est un trait.
 */
internal fun DrawScope.drawMark(kind: EventKind, from: Float, to: Float, data: DataColors, inset: Dp = 4.dp, corner: Dp = 4.dp) {
    val top = inset.toPx()
    val height = size.height - 2 * top
    val width = (to - from).coerceAtLeast(MinBarWidth.toPx())
    when (kind) {
        EventKind.Sleep -> bar(data.sleep, from, top, width, height, corner)
        EventKind.TummyTime, EventKind.Contraction -> bar(data.other, from, top, width, height, corner)
        EventKind.Outing -> hatch(data.outing, Offset(from, top), Size(maxOf(width, MinOutingWidth.toPx()), height))
        EventKind.Breastfeeding -> bar(data.feeding, from, top, maxOf(width, FeedWidth.toPx()), height, minOf(corner, 3.dp))
        EventKind.Bottle -> bar(data.bottle, from - FeedWidth.toPx() / 2, top, FeedWidth.toPx(), height, corner)
        EventKind.Diaper -> drawCircle(data.diaper, 4.dp.toPx(), Offset(from, center.y))
        // Sans frise dans le jour : seulement sous la poignée qui règle leur heure.
        EventKind.Medication -> drawDiamond(data.other, Offset(from, center.y), 4.dp)
        EventKind.Temperature -> drawCircle(data.other, 4.dp.toPx(), Offset(from, center.y))
    }
}

private fun DrawScope.bar(color: Color, x: Float, top: Float, width: Float, height: Float, corner: Dp) =
    drawRoundRect(color, Offset(x, top), Size(width, height), CornerRadius(minOf(corner.toPx(), width / 2)))

/** Le losange d'un médicament. */
internal fun DrawScope.drawDiamond(color: Color, at: Offset, reach: Dp) = rotate(45f, at) {
    reach.toPx().let { drawRect(color, at - Offset(it, it), Size(it * 2, it * 2)) }
}

/** Où tombe une saisie dans la largeur, avec ce qu'il faut de place à un biberon ou une couche. */
internal fun DrawScope.boundsOf(kind: EventKind, from: Float, to: Float): Rect = when (kind) {
    EventKind.Bottle, EventKind.Diaper -> 4.dp.toPx().let { Rect(from - it, 0f, from + it, size.height) }
    EventKind.Breastfeeding -> Rect(from, 0f, maxOf(to, from + FeedWidth.toPx()), size.height)
    else -> Rect(from, 0f, maxOf(to, from + MinBarWidth.toPx()), size.height)
}

/** Le cadre de la saisie affichée. Il déborde de sa frise, pour se voir. */
internal fun DrawScope.drawSelection(bounds: Rect, color: Color) {
    val line = 2.dp.toPx()
    val shown = Rect(bounds.left - 4.dp.toPx(), bounds.top - 5.dp.toPx(), bounds.right + 4.dp.toPx(), bounds.bottom + 5.dp.toPx())
    drawRoundRect(color, shown.topLeft, shown.size, CornerRadius(6.dp.toPx()), Stroke(line))
}

/** Le trait de « maintenant ». */
internal fun DrawScope.drawNow(x: Float, color: Color) {
    val line = 2.dp.toPx()
    drawRoundRect(color, Offset(x - line / 2, 0f), Size(line, size.height), CornerRadius(line / 2))
}
