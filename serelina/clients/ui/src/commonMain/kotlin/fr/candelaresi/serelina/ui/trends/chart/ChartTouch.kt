package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
}

/** [key] : un autre graphique ou une autre période n'a plus rien de touché. */
@Composable
internal fun rememberChartTouch(vararg key: Any): ChartTouch {
    val pinned = rememberSaveable(*key) { mutableStateOf<Int?>(null) }
    return remember(pinned) { ChartTouch(pinned) }
}

/**
 * Toucher un jour, glisser de côté pour passer de l'un à l'autre, ou le survoler à la souris (planches H4.4 et H10.2).
 * [indexAt] : ce qui est à cet endroit, de 0 (à gauche) à 1.
 */
internal fun Modifier.chartTouch(touch: ChartTouch, key: Any, indexAt: (Float) -> Int?): Modifier = this
    .pointerInput(key) {
        detectTapGestures { at -> indexAt(at.x / size.width).let { touch.pinned = if (it == touch.pinned) null else it } }
    }
    .pointerInput(key) {
        horizontalDrags(onStart = {}, onEnd = {}, onCancel = {}) { touch.pinned = indexAt((it / size.width).coerceIn(0f, 1f)) }
    }
    .pointerInput(key) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val mouse = event.changes.firstOrNull()?.takeIf { it.type == PointerType.Mouse } ?: continue
                when (event.type) {
                    PointerEventType.Enter, PointerEventType.Move -> touch.hovered = indexAt((mouse.position.x / size.width).coerceIn(0f, 1f))
                    PointerEventType.Exit -> touch.hovered = null
                }
            }
        }
    }

/** Pour le lecteur d'écran : un curseur qui passe d'un jour à l'autre, et dit [current]. [description] : le graphique. */
internal fun Modifier.chartSemantics(touch: ChartTouch, count: Int, description: String, current: String?): Modifier = clearAndSetSemantics {
    contentDescription = description
    if (count == 0) return@clearAndSetSemantics
    if (current != null) stateDescription = current
    progressBarRangeInfo = ProgressBarRangeInfo((touch.shown ?: (count - 1)).toFloat(), 0f..(count - 1).toFloat(), (count - 2).coerceAtLeast(0))
    setProgress { value ->
        touch.pinned = value.roundToInt().coerceIn(0, count - 1)
        true
    }
}
