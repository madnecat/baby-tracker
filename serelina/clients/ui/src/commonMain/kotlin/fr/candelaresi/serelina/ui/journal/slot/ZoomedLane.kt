package fr.candelaresi.serelina.ui.journal.slot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.journal.lane.AxisHour
import fr.candelaresi.serelina.ui.journal.lane.DaySpan
import fr.candelaresi.serelina.ui.journal.lane.HourAxis
import fr.candelaresi.serelina.ui.journal.lane.Mark
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.journal.lane.drawMark
import fr.candelaresi.serelina.ui.journal.lane.drawNow
import fr.candelaresi.serelina.ui.journal.lane.horizontalDrags
import fr.candelaresi.serelina.ui.journal.lane.of
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.slot_zoom
import fr.candelaresi.serelina.ui.theme.DataColors
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.spokenTime
import kotlin.math.abs
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

private val LaneHeight = 64.dp

/** Une poignée : étroite à voir, mais toute la hauteur de la frise se tire. */
private val HandleWidth = 10.dp
private val HandleHeight = 38.dp

/**
 * La frise agrandie autour d'un créneau, avec ses deux poignées (planches H3.6 et H2.12) ; une seule pour une contraction. [others] : les saisies voisines.
 * [title] : `null` quand il est déjà écrit au-dessus. [adding] : le créneau n'est pas encore noté, il n'a qu'un voile. [movable] : faux avec des pauses, que déplacer d'un bloc effacerait. Pour le lecteur d'écran, les heures se règlent dessous.
 */
@Composable
internal fun ZoomedLane(title: String?, slot: Slot, others: List<Mark>, now: Instant, adding: Boolean = false, movable: Boolean = true, onChange: (Slot) -> Unit) {
    var dragging by remember { mutableStateOf(false) }
    // La fenêtre ne bouge pas sous le doigt : elle se recentre une fois la poignée lâchée.
    var frozen by remember { mutableStateOf(slot.zoom(now)) }
    if (!dragging) frozen = slot.zoom(now)
    val span = frozen
    val colors = Serelina.colors
    val handle = Serelina.surface.background
    Column(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.spacedBy(Space.s)) {
        if (title != null) CardHeader(title) { CardLabel(stringResource(Res.string.slot_zoom, spokenTime(span.from), spokenTime(span.to))) }
        Canvas(Modifier.fillMaxWidth().height(LaneHeight).handles(slot, span, now, movable, { dragging = it }, onChange)) {
            val line = Sizes.hairline.toPx()
            clipRect {
                // Hors de la fenêtre, une saisie se dessinerait sur le bord.
                others.filter { it.from < span.to && it.end(now) >= span.from }.forEach { drawMark(it.kind, span.at(it.from) * size.width, span.at(it.end(now)) * size.width, colors.data, inset = 12.dp, corner = 6.dp) }
            }
            // Le cadre s'arrête à maintenant : aucune poignée ne va plus loin.
            val past = span.at(now) * size.width
            drawRoundRect(colors.line, Offset(line / 2, line / 2), Size(past - line, size.height - line), CornerRadius(8.dp.toPx()), Stroke(line))
            if (now in span.from..<span.to) drawNow(past, colors.text)
            drawSlot(slot, span, now, adding, colors.data, colors.text, handle)
        }
        HourAxis(axisHours(span))
    }
}

/** Les heures sous la frise : quatre ou cinq, à écart égal. */
@Composable
private fun axisHours(span: DaySpan): List<AxisHour> {
    val clock = LocalHouseholdClock.current
    val total = span.length.inWholeHours.toInt()
    val step = listOf(1, 2, 3, 4, 6).firstOrNull { total % it == 0 && total / it <= 4 } ?: (total / 2)
    return (0..total step step).map { AxisHour(spokenTime(clock.local(span.from + it.hours).time), it / total.toFloat()) }
}

private fun DrawScope.drawSlot(slot: Slot, span: DaySpan, now: Instant, adding: Boolean, data: DataColors, line: Color, handle: Color) {
    val from = span.at(slot.start) * size.width
    val to = span.at(slot.shownEnd(now)) * size.width
    val top = 4.dp.toPx()
    val block = Size((to - from).coerceAtLeast(1f), size.height - 2 * top)
    val corner = CornerRadius(8.dp.toPx())
    if (!slot.single) {
        drawRoundRect(if (adding) line.copy(alpha = 0.10f) else data.of(slot.kind), Offset(from, top), block, corner)
        drawRoundRect(line, Offset(from, top), block, corner, Stroke(2.dp.toPx()))
    } else {
        drawMark(slot.kind, from, to, data)
    }
    drawHandle(from, line, handle)
    if (slot.end != null && !slot.byLength) drawHandle(to, line, handle)
}

private fun DrawScope.drawHandle(x: Float, line: Color, fill: Color) {
    val size = Size(HandleWidth.toPx(), HandleHeight.toPx())
    val topLeft = Offset(x - size.width / 2, center.y - size.height / 2)
    val corner = CornerRadius(size.width / 2)
    drawRoundRect(fill, topLeft, size, corner)
    drawRoundRect(line, topLeft, size, corner, Stroke(2.dp.toPx()))
}

/** Ce que tient le doigt. */
private enum class Grip { Start, End, Whole }

/** Tirer près d'une poignée la déplace ; tirer au milieu déplace tout le créneau. Un petit « clic » à chaque pas. */
@Composable
private fun Modifier.handles(slot: Slot, span: DaySpan, now: Instant, movable: Boolean, onDragging: (Boolean) -> Unit, onChange: (Slot) -> Unit): Modifier {
    val currentSlot by rememberUpdatedState(slot)
    val currentSpan by rememberUpdatedState(span)
    val currentNow by rememberUpdatedState(now)
    val currentOnChange by rememberUpdatedState(onChange)
    val haptics = LocalHapticFeedback.current
    return pointerInput(movable) {
        var grip = Grip.Start
        var grabbed = 0f
        var from = currentSlot
        fun place(time: Instant) = currentSpan.at(time) * size.width
        horizontalDrags(
            onStart = { x ->
                from = currentSlot
                grabbed = x
                val start = place(from.start)
                val end = place(from.shownEnd(currentNow))
                val quarter = (end - start) / 4
                grip = when {
                    from.end == null -> Grip.Start
                    from.byLength -> Grip.Whole
                    movable && x in start + quarter..end - quarter && end - start > 4 * HandleWidth.toPx() -> Grip.Whole
                    abs(x - start) <= abs(x - end) -> Grip.Start
                    else -> Grip.End
                }
                onDragging(true)
            },
            onEnd = { onDragging(false) },
            onCancel = { onDragging(false) },
        ) { x ->
            val moved = currentSpan.length * ((x - grabbed) / size.width).toDouble()
            val next = when (grip) {
                Grip.Start -> from.startingAt(from.start + moved, currentNow)
                Grip.End -> from.endingAt((from.end ?: from.start) + moved, currentNow)
                Grip.Whole -> from.movedTo(from.start + moved, currentNow)
            }
            if (next != currentSlot) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                currentOnChange(next)
            }
        }
    }
}
