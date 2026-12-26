package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import fr.candelaresi.serelina.ui.journal.lane.horizontalDrags
import kotlin.math.roundToInt

/** Le jour ou la mesure sous la souris, sinon celui touché en dernier. `null` : aucun, pas de bulle. */
@Stable
internal class ChartTouch(pinned: MutableState<Int?>) {
    var pinned by pinned
    var hovered by mutableStateOf<Int?>(null)
    val shown get() = hovered ?: pinned

    /** Le doigt est sur ce graphique : c'est lui qui décide de sa bulle. */
    var held = false
}

/** [key] : un autre graphique ou une autre période n'a plus rien de touché. */
@Composable
internal fun rememberChartTouch(vararg key: Any): ChartTouch {
    val pinned = rememberSaveable(*key) { mutableStateOf<Int?>(null) }
    val touch = remember(pinned) { ChartTouch(pinned) }
    val bubbles = LocalOpenBubbles.current
    DisposableEffect(bubbles, touch) {
        bubbles.add(touch)
        onDispose { bubbles.remove(touch) }
    }
    return touch
}

/**
 * Toucher un jour, glisser de côté pour passer de l'un à l'autre, ou le survoler à la souris (planches H4.4 et H10.2).
 * [indexAt] : ce qui est à cet endroit, de 0 à 1 depuis la gauche et le haut ; sans hauteur pendant qu'on glisse de côté.
 */
@Composable
internal fun Modifier.chartTouch(touch: ChartTouch, indexAt: (x: Float, y: Float?) -> Int?): Modifier {
    // Le dessin change sous le doigt, avec l'heure ou une nouvelle saisie : le geste garde le sien, et cherche dans le dernier.
    val find by rememberUpdatedState(indexAt)
    return chartGestures(touch) { x, y -> find(x.coerceIn(0f, 1f), y) }
}

private fun Modifier.chartGestures(touch: ChartTouch, indexAt: (x: Float, y: Float?) -> Int?): Modifier = this
    .pointerInput(touch) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            touch.held = true
            try {
                do {
                    val event = awaitPointerEvent()
                } while (event.changes.any { it.pressed })
            } finally {
                touch.held = false
            }
        }
    }
    .pointerInput(touch) {
        detectTapGestures { at -> indexAt(at.x / size.width, at.y / size.height).let { touch.pinned = if (it == touch.pinned) null else it } }
    }
    .pointerInput(touch) {
        horizontalDrags(onStart = {}, onEnd = {}, onCancel = {}) { touch.pinned = indexAt(it / size.width, null) }
    }
    .pointerInput(touch) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val mouse = event.changes.firstOrNull()?.takeIf { it.type == PointerType.Mouse } ?: continue
                when (event.type) {
                    PointerEventType.Enter, PointerEventType.Move -> touch.hovered = indexAt(mouse.position.x / size.width, mouse.position.y / size.height)
                    PointerEventType.Exit -> touch.hovered = null
                }
            }
        }
    }

/** Pour le lecteur d'écran : un curseur qui passe d'un jour à l'autre, et dit [current] : celui touché, sinon le dernier. [description] : le graphique. */
internal fun Modifier.chartSemantics(touch: ChartTouch, count: Int, description: String, current: BubbleText?): Modifier = clearAndSetSemantics {
    contentDescription = description
    if (count == 0) return@clearAndSetSemantics
    if (current != null) stateDescription = current.spoken
    progressBarRangeInfo = ProgressBarRangeInfo((touch.shown ?: (count - 1)).toFloat(), 0f..(count - 1).toFloat(), (count - 2).coerceAtLeast(0))
    setProgress { value ->
        touch.pinned = value.roundToInt().coerceIn(0, count - 1)
        true
    }
}
