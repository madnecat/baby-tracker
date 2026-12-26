package fr.candelaresi.serelina.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.UpdateMeRequest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.SessionState
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.journal.read
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.LocalSettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import fr.candelaresi.serelina.ui.theme.ThemeChoice
import fr.candelaresi.serelina.ui.units.Units
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * La langue, l'apparence et les unités du compte connecté. La langue et l'apparence restent aussi sur l'appareil, pour
 * ouvrir l'app comme on l'a laissée.
 *
 * Sans compte, la langue choisie sur l'écran de bienvenue ne vaut que pour cet appareil ; à la connexion, celle du compte
 * la remplace.
 */
internal class AccountPreferences(private val session: AccountSession, private val settings: LocalSettings, private val scope: CoroutineScope) : Preferences {
    /** `null` : celle de l'appareil. */
    var language by mutableStateOf(settings.read(SettingKeys.LANGUAGE)?.let(AppLanguage::of))
        private set
    override var theme by mutableStateOf(ThemeChoice.of(settings.read(SettingKeys.THEME)))
        private set
    override var units by mutableStateOf(Units.Metric)
        private set
    override var problem by mutableStateOf<ApiProblem?>(null)
        private set

    private var sending = false

    /** Choisi pendant un envoi : part juste après. */
    private var waiting: UpdateMeRequest? = null

    init {
        scope.launch {
            session.state.collect {
                when (it) {
                    // Pendant un envoi, le compte dit encore l'ancien choix.
                    is SessionState.SignedIn -> if (!sending) follow(it.me)
                    // Le prochain compte a ses propres choix. La langue, elle, est celle de l'écran de bienvenue.
                    SessionState.SignedOut -> {
                        waiting = null
                        show(ThemeChoice.Auto)
                    }
                    SessionState.Starting, is SessionState.Unavailable -> Unit
                }
            }
        }
    }

    override fun choose(theme: ThemeChoice) {
        show(theme)
        send(UpdateMeRequest(theme = theme.code))
    }

    override fun choose(units: Units) {
        this.units = units
        send(UpdateMeRequest(units = units.code))
    }

    override fun choose(language: AppLanguage) {
        show(language)
        send(UpdateMeRequest(language = language.code))
    }

    override fun opened() {
        problem = null
    }

    private fun follow(me: MeResponse) {
        show(ThemeChoice.of(me.theme))
        show(AppLanguage.of(me.language))
        units = Units.of(me.units)
    }

    private fun show(theme: ThemeChoice) {
        this.theme = theme
        settings.write(SettingKeys.THEME, theme.code)
    }

    private fun show(language: AppLanguage) {
        this.language = language
        settings.write(SettingKeys.LANGUAGE, language.code)
    }

    private fun send(changes: UpdateMeRequest) {
        if (session.state.value !is SessionState.SignedIn) return
        problem = null
        waiting = waiting?.with(changes) ?: changes
        if (sending) return
        sending = true
        scope.launch {
            var failed: ApiProblem? = null
            while (failed == null) {
                val next = waiting ?: break
                waiting = null
                failed = session.update(next).problem
            }
            waiting = null
            sending = false
            problem = failed
            // Après un échec, l'ancien choix revient.
            (session.state.value as? SessionState.SignedIn)?.let { follow(it.me) }
        }
    }
}

/** Les deux changements en un ; le plus récent l'emporte. */
private fun UpdateMeRequest.with(newer: UpdateMeRequest) = UpdateMeRequest(
    displayName = newer.displayName ?: displayName,
    language = newer.language ?: language,
    units = newer.units ?: units,
    theme = newer.theme ?: theme,
)
