package fr.candelaresi.serelina.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiClient
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.live.ApiLiveSocket
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.platform.AppPlatform

/**
 * Ce qui vit aussi longtemps que l'app : le client HTTP, la session, le temps réel. L'équivalent de services
 * enregistrés en `AddSingleton`, construits ici à la main.
 *
 * Un `ViewModel` survit à une fenêtre recréée (déplier un téléphone Android, tourner une tablette). Chaque écran qui
 * charge des données a le sien, gardé tant que l'écran est dans la pile de navigation.
 */
internal class AppModel(platform: AppPlatform) : ViewModel() {
    private val client = ApiClient(platform)
    val api = SerelinaApi(client)
    val session = AccountSession(client)
    val live = LiveUpdates(session, ApiLiveSocket(client))

    override fun onCleared() = client.close()
}

/** Temps réel au premier plan seulement : en arrière-plan il s'arrête, et au retour tout se recharge. */
@Composable
internal fun FollowWhileVisible(live: LiveUpdates) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, live) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { live.run() }
    }
}
