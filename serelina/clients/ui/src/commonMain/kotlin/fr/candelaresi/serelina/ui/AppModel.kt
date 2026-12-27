package fr.candelaresi.serelina.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiClient
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.SessionState
import fr.candelaresi.serelina.ui.household.KnownHousehold
import fr.candelaresi.serelina.ui.live.ApiLiveSocket
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.lockscreen.LockScreenSync
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.settings.AccountPreferences
import fr.candelaresi.serelina.ui.time.KnownNight
import kotlinx.coroutines.launch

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

    /** La plage de nuit du foyer, connue avant toute réponse. */
    val night = KnownNight(platform.settings)

    /** Le dernier foyer affiché, pour expliquer qu'on n'y a plus accès. */
    val household = KnownHousehold(platform.settings)

    /** La langue, l'apparence et les unités du compte, connues dès l'ouverture. */
    val preferences = AccountPreferences(session, platform.settings, viewModelScope)

    /** Les minuteurs sur l'écran verrouillé. */
    val lockScreen = LockScreenSync(platform.lockScreen, platform.settings)

    init {
        // L'app a pu être arrêtée pendant un partage.
        platform.device.forgetSharedFile()
        viewModelScope.launch {
            session.state.collect {
                if (it == SessionState.SignedOut) {
                    night.forget()
                    lockScreen.clear()
                    platform.device.forgetSharedFile()
                }
            }
        }
    }

    override fun onCleared() = client.close()
}
