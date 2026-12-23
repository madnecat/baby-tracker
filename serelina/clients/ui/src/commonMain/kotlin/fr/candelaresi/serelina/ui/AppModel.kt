package fr.candelaresi.serelina.ui

import androidx.lifecycle.ViewModel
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
    val live = LiveUpdates(session, ApiLiveSocket(client, platform::trace))

    override fun onCleared() = client.close()
}
