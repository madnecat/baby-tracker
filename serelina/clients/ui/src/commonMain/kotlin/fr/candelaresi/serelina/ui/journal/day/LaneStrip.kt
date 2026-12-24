package fr.candelaresi.serelina.ui.journal.day

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.journal.lane.DaySpan
import fr.candelaresi.serelina.ui.journal.lane.Mark
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.journal.lane.boundsOf
import fr.candelaresi.serelina.ui.journal.lane.drawMark
import fr.candelaresi.serelina.ui.journal.lane.drawSelection
import fr.candelaresi.serelina.ui.journal.lane.horizontalDrags
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import kotlin.math.abs
import kotlin.time.Instant

/** À cette distance d'une saisie, le doigt la touche encore. */
private val Reach = 14.dp

/**
 * Une frise couchée : son cadre, ses saisies, et ce qu'on y dessine. Elle se touche aussi dans les [margin] au-dessus et
 * au-dessous. [draws] : le type que dessine un glissement sur une zone vide ; `null`, aucun.
 */
@Composable
internal fun LaneStrip(marks: List<Mark>, span: DaySpan, now: Instant, selected: String?, height: Dp, margin: Dp, draws: EventKind?, actions: LaneActions?) {
    val colors = Serelina.colors
    var drawn by remember { mutableStateOf<Slot?>(null) }
    val touch = if (actions == null) Modifier else Modifier.laneTouch(marks, span, now, draws, actions) { drawn = it }
    Canvas(Modifier.fillMaxWidth().height(height + margin * 2).then(touch)) {
        inset(horizontal = 0f, vertical = margin.toPx()) {
            val corner = CornerRadius(minOf(6.dp.toPx(), size.height / 2))
            val line = Sizes.hairline.toPx()
            marks.forEach { drawMark(it.kind, span.at(it.from) * size.width, span.at(it.end(now)) * size.width, colors.data, inset = if (height < 16.dp) 0.dp else 4.dp) }
            drawRoundRect(colors.line, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), corner, Stroke(line))
            marks.find { it.eventId == selected }?.let {
                drawSelection(boundsOf(it.kind, span.at(it.from) * size.width, span.at(it.end(now)) * size.width), colors.text)
            }
            drawn?.let { drawDraft(span.at(it.start) * size.width, span.at(it.shownEnd(now)) * size.width, colors.text) }
        }
    }
}

/** Le créneau en train d'être dessiné : en pointillés, rien n'est encore noté. */
private fun DrawScope.drawDraft(from: Float, to: Float, color: Color) {
    val dash = 4.dp.toPx()
    drawRoundRect(color.copy(alpha = 0.12f), Offset(from, 0f), Size(to - from, size.height), CornerRadius(dash))
    drawRoundRect(color, Offset(from, 0f), Size(to - from, size.height), CornerRadius(dash), Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash / 2))))
}

@Composable
private fun Modifier.laneTouch(marks: List<Mark>, span: DaySpan, now: Instant, draws: EventKind?, actions: LaneActions, onDraft: (Slot?) -> Unit): Modifier {
    // Sans relancer le geste en cours quand la minute change.
    val currentMarks by rememberUpdatedState(marks)
    val currentNow by rememberUpdatedState(now)
    val currentActions by rememberUpdatedState(actions)
    val tap = pointerInput(span) {
        detectTapGestures { at ->
            fun x(time: Instant) = span.at(time) * size.width
            fun distance(mark: Mark) = if (at.x in x(mark.from)..x(mark.end(currentNow))) 0f else minOf(abs(at.x - x(mark.from)), abs(at.x - x(mark.end(currentNow))))
            val nearest = currentMarks.minByOrNull(::distance) ?: return@detectTapGestures
            if (distance(nearest) <= Reach.toPx()) currentActions.onOpen(nearest.eventId)
        }
    }
    if (draws == null) return tap
    return tap.pointerInput(span, draws) {
        var from = span.from
        var slot: Slot? = null
        fun show(value: Slot?) {
            slot = value
            onDraft(value)
        }
        horizontalDrags(
            onStart = { from = span.timeAt(it / size.width) },
            onEnd = {
                slot?.let { currentActions.onDraw(it) }
                show(null)
            },
            onCancel = { show(null) },
        ) { x ->
            show(Slot.drawn(draws, from, span.timeAt(x / size.width), currentMarks, span, currentNow))
        }
    }
}
