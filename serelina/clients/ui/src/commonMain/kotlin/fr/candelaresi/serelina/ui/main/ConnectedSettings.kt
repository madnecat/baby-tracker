package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.viewmodel.compose.viewModel
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.AppModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.UnsavedSetting
import fr.candelaresi.serelina.ui.settings.Account
import fr.candelaresi.serelina.ui.settings.AccountActionModel
import fr.candelaresi.serelina.ui.settings.AccountDeletionModel
import fr.candelaresi.serelina.ui.settings.HouseholdExportModel
import fr.candelaresi.serelina.ui.settings.HouseholdFormModel
import fr.candelaresi.serelina.ui.settings.NameModel
import fr.candelaresi.serelina.ui.settings.PasswordModel
import fr.candelaresi.serelina.ui.settings.PasswordResetModel
import fr.candelaresi.serelina.ui.settings.ServerVersionModel
import fr.candelaresi.serelina.ui.settings.SettingsSession
import fr.candelaresi.serelina.ui.settings.TestChoice
import fr.candelaresi.serelina.ui.time.NightRange
import fr.candelaresi.serelina.ui.today.TodayModel

/** Les modèles des Réglages. [today] : l'écran affiché, dont les heures suivent la plage de nuit et le fuseau. */
@Composable
internal fun connectedSettings(
    app: AppModel,
    account: String,
    me: MeResponse,
    household: MeHousehold,
    today: TodayModel,
    tests: List<TestChoice>,
    onUnseen: (Panel) -> Unit,
): SettingsSession {
    val api = app.api
    // Les modèles restent quand on change de personne ou de fuseau : ils relisent celle affichée alors.
    val currentToday by rememberUpdatedState(today)
    return SettingsSession(
        Account(me.displayName, me.email, me.healthConsentAt),
        app.preferences,
        nightRange = viewModel(key = "settings-night/$account") {
            HouseholdFormModel(api, household.id, { app.householdChanged(it, currentToday) }) { onUnseen(Panel.SettingNotSaved(UnsavedSetting.NightRange)) }
        },
        timeZone = viewModel(key = "settings-timezone/$account") {
            HouseholdFormModel(api, household.id, { app.householdChanged(it, currentToday) }) { onUnseen(Panel.SettingNotSaved(UnsavedSetting.TimeZone)) }
        },
        name = viewModel(key = "settings-name/$account") { NameModel(app.session) { onUnseen(Panel.SettingNotSaved(UnsavedSetting.Name)) } },
        logout = viewModel(key = "settings-logout/$account") { AccountActionModel(app.session::logout) },
        logoutOthers = viewModel(key = "settings-logout-others/$account") { AccountActionModel(api::logoutOthers) },
        export = viewModel(key = "settings-export/$account") { HouseholdExportModel(api, household.id) { currentToday.clock.today() } },
        passwordReset = viewModel(key = "settings-password-reset/$account") { PasswordResetModel(api, me.email) },
        // Sans clé du compte : gardés par l'écran qui les affiche, et refaits à chaque visite.
        password = { viewModel { PasswordModel(api) } },
        deletion = { viewModel { AccountDeletionModel(app.session) } },
        serverVersion = { viewModel { ServerVersionModel(api) }.version },
        tests,
    )
}

/** La plage de nuit ou le fuseau a changé : la nuit de l'ouverture, le compte (qui dit le fuseau) et Aujourd'hui suivent. */
private suspend fun AppModel.householdChanged(household: HouseholdResponse, today: TodayModel) {
    NightRange.of(household.nightStart, household.nightEnd, household.timezone)?.let(night::received)
    session.refresh()
    today.refresh()
}

/** Dans les versions de test : le rendu de nuit en plein jour. */
internal fun nightTrialChoice(on: Boolean, onChange: (Boolean) -> Unit) =
    TestChoice("Rendu de nuit", listOf("Selon l’heure", "Toujours"), if (on) 1 else 0) { onChange(it == 1) }
