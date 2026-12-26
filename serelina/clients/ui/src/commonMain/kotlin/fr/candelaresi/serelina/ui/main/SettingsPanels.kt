package fr.candelaresi.serelina.ui.main

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.navigation.UnsavedSetting
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.data_consent
import fr.candelaresi.serelina.ui.resources.export_title
import fr.candelaresi.serelina.ui.resources.flow_retry
import fr.candelaresi.serelina.ui.resources.settings_night
import fr.candelaresi.serelina.ui.resources.settings_not_saved
import fr.candelaresi.serelina.ui.resources.settings_not_saved_text
import fr.candelaresi.serelina.ui.resources.settings_timezone
import fr.candelaresi.serelina.ui.resources.signup_name
import fr.candelaresi.serelina.ui.settings.ExportSheet
import fr.candelaresi.serelina.ui.settings.HealthConsentSheet
import fr.candelaresi.serelina.ui.settings.TimeZoneSheet
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.stringResource

/** Les feuilles des Réglages : le fuseau, l'export, le consentement, et un réglage qui n'est pas passé. */
internal class SettingsPanels(private val navigator: Navigator, private val data: MainData, private val actions: MainActions) {
    private val session get() = data.settings

    /** `null` : [panel] n'est pas à elles. */
    @Composable
    fun title(panel: Panel): String? = when (panel) {
        Panel.TimeZone -> stringResource(Res.string.settings_timezone)
        is Panel.Export -> stringResource(Res.string.export_title)
        Panel.HealthConsent -> stringResource(Res.string.data_consent)
        is Panel.SettingNotSaved -> stringResource(Res.string.settings_not_saved)
        else -> null
    }

    @Composable
    fun ColumnScope.Content(panel: Panel, close: () -> Unit) {
        when (panel) {
            Panel.TimeZone -> TimeZoneSheet(session.timeZone, close)
            is Panel.Export -> ExportSheet(session.export, actions.device) { if (panel.then == null) close() else navigator.openPanel(panel.then) }
            Panel.HealthConsent -> HealthConsentSheet(navigator, close)
            is Panel.SettingNotSaved -> NotSaved(panel.setting, close)
            else -> Unit
        }
    }

    @Composable
    private fun NotSaved(setting: UnsavedSetting, close: () -> Unit) {
        val name = when (setting) {
            UnsavedSetting.NightRange -> Res.string.settings_night
            UnsavedSetting.TimeZone -> Res.string.settings_timezone
            UnsavedSetting.Name -> Res.string.signup_name
        }
        Text(stringResource(Res.string.settings_not_saved_text, stringResource(name)), style = Serelina.type.body)
        PrimaryButton(stringResource(Res.string.flow_retry), { again(setting, close) }, Modifier.fillMaxWidth())
        TextAction(stringResource(Res.string.action_close), close, Modifier.fillMaxWidth())
    }

    /** Rouvre là où l'on avait fait le changement, d'où qu'on soit. */
    private fun again(setting: UnsavedSetting, close: () -> Unit) {
        val screen = when (setting) {
            UnsavedSetting.TimeZone -> return navigator.openPanel(Panel.TimeZone)
            UnsavedSetting.NightRange -> SettingKind.NightRange
            UnsavedSetting.Name -> SettingKind.Account
        }
        navigator.openSettings()
        navigator.choose(Screen.Setting(screen))
        close()
    }
}
