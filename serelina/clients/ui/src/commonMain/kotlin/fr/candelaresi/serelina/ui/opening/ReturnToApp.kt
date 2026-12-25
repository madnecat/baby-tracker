package fr.candelaresi.serelina.ui.opening

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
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
    // Gardée quand Android recrée l'écran pendant l'absence (thème sombre du soir, téléphone déplié).
    var leftAt by rememberSaveable { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val currentOnReturn by rememberUpdatedState(onReturn)
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (leftAt == null) leftAt = Clock.System.now().toEpochMilliseconds() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        val left = leftAt ?: return@LifecycleEventEffect
        // Sans attendre son tour : la fleur est déjà là à la première image.
        scope.launch(start = CoroutineStart.UNDISPATCHED) { currentOnReturn(Clock.System.now() - Instant.fromEpochMilliseconds(left)) }
    }
    // Pas à ON_START : l'iPhone y repasse, app fermée, le temps de refaire l'image de l'app.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { leftAt = null }
}
