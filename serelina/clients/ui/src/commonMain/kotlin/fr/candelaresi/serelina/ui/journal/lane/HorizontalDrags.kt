package fr.candelaresi.serelina.ui.journal.lane

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.input.pointer.PointerInputScope

/**
 * Un glissement de côté, qui laisse la page défiler de haut en bas. [onStart] reçoit l'endroit où le doigt s'est posé : celui
 * de Compose donne l'endroit où le glissement est reconnu, presque une heure plus loin sur une frise de téléphone.
 */
internal suspend fun PointerInputScope.horizontalDrags(onStart: (x: Float) -> Unit, onEnd: () -> Unit, onCancel: () -> Unit, onDrag: (x: Float) -> Unit) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
    onStart(down.position.x)
    onDrag(drag.position.x)
    val finished = horizontalDrag(drag.id) { change ->
        change.consume()
        onDrag(change.position.x)
    }
    if (finished) onEnd() else onCancel()
}
