package fr.candelaresi.serelina.ui.live

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle

/** Temps réel au premier plan seulement : en arrière-plan il s'arrête, et au retour tout se recharge. */
@Composable
internal fun FollowWhileVisible(live: LiveUpdates) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, live) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { live.run() }
    }
}
