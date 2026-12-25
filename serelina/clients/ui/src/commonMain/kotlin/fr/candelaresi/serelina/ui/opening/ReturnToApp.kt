package fr.candelaresi.serelina.ui.opening

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch

/** Appelle [onReturn] quand l'app revient au premier plan, avec la durée de l'absence. Pas au lancement. */
@Composable
internal fun ReturnToApp(onReturn: suspend (Duration) -> Unit) {
    // L'heure du téléphone, et pas un chronomètre : celui de l'iPhone s'arrête quand le téléphone dort.
    var leftAt by remember { mutableStateOf<Instant?>(null) }
    val scope = rememberCoroutineScope()
    val currentOnReturn by rememberUpdatedState(onReturn)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { leftAt = Clock.System.now() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        val left = leftAt ?: return@LifecycleEventEffect
        leftAt = null
        // Sans attendre son tour : la fleur est déjà là à la première image.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { currentOnReturn(Clock.System.now() - left) }
    }
}
