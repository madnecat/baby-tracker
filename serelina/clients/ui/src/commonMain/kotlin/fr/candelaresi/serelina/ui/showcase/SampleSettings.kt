package fr.candelaresi.serelina.ui.showcase

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import fr.candelaresi.serelina.ui.account.EmailResend
import fr.candelaresi.serelina.ui.account.NewPassword
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.platform.APP_VERSION
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.DeviceFile
import fr.candelaresi.serelina.ui.settings.Account
import fr.candelaresi.serelina.ui.settings.AccountAction
import fr.candelaresi.serelina.ui.settings.AccountDeletion
import fr.candelaresi.serelina.ui.settings.ExportFormat
import fr.candelaresi.serelina.ui.settings.HouseholdExport
import fr.candelaresi.serelina.ui.settings.HouseholdForm
import fr.candelaresi.serelina.ui.settings.NameForm
import fr.candelaresi.serelina.ui.settings.PasswordForm
import fr.candelaresi.serelina.ui.settings.PasswordReset
import fr.candelaresi.serelina.ui.settings.Preferences
import fr.candelaresi.serelina.ui.settings.SettingsSession
import fr.candelaresi.serelina.ui.settings.TestChoice
import fr.candelaresi.serelina.ui.theme.ThemeChoice
import fr.candelaresi.serelina.ui.units.Units
import fr.candelaresi.serelina.ui.welcome.LanguageChoice
import kotlinx.coroutines.MainScope
import kotlinx.datetime.LocalDate

/** Les Réglages de la page de démonstration : tout répond, rien ne s'enregistre. [onQuit] : « Se déconnecter » en sort. */
internal class SampleSettings(
    private val language: LanguageChoice,
    private val household: SampleHousehold,
    initialTheme: ThemeChoice,
    private val today: () -> LocalDate,
    private val onQuit: () -> Unit,
) {
    val preferences = SamplePreferences(initialTheme)
    private var name by mutableStateOf("Thomas")
    private val nightRange = HouseholdChange()
    private val timeZone = HouseholdChange()
    private val rename = Rename()
    private val logout = InstantAction(onQuit)
    private val logoutOthers = InstantAction {}
    private val export = ExportForm()
    private val reset = ResetLink()

    /** [caregiver] : la nounou est connectée, à la place de Thomas. */
    fun session(caregiver: String?, tests: List<TestChoice>) = SettingsSession(
        Account(caregiver ?: name, if (caregiver == null) "thomas@exemple.fr" else "nounou@exemple.fr", "2025-09-02T08:00:00Z"),
        preferences,
        nightRange,
        timeZone,
        rename,
        logout,
        logoutOthers,
        export,
        reset,
        password = { remember { PasswordChange() } },
        deletion = { remember { AccountLeaves() } },
        serverVersion = { APP_VERSION },
        tests,
    )

    inner class SamplePreferences(theme: ThemeChoice) : Preferences {
        override var theme by mutableStateOf(theme)
            private set
        override var units by mutableStateOf(Units.Metric)
            private set
        override val problem: ApiProblem? = null

        override fun choose(theme: ThemeChoice) {
            this.theme = theme
        }

        override fun choose(units: Units) {
            this.units = units
        }

        override fun choose(language: AppLanguage) = this@SampleSettings.language.onChange(language)

        override fun opened() = Unit
    }

    private inner class HouseholdChange : SampleSending<Unit>(), HouseholdForm {
        override fun change(changes: UpdateHouseholdRequest) {
            household.change(changes)
            done = Unit
        }
    }

    private inner class Rename : SampleSending<Unit>(), NameForm {
        override fun rename(name: String) {
            this@SampleSettings.name = name
            done = Unit
        }
    }

    private class InstantAction(private val action: () -> Unit) : SampleSending<Unit>(), AccountAction {
        override fun run() {
            action()
            done = Unit
        }
    }

    private inner class ExportForm : SampleSending<DeviceFile>(), HouseholdExport {
        override val format: ExportFormat? = null

        override fun export(format: ExportFormat) {
            done = format.file(today(), ByteArray(0))
        }
    }

    private class ResetLink : SampleSending<Unit>(), PasswordReset {
        override val resend = EmailResend(MainScope())

        override fun request() = Unit
    }

    private class PasswordChange : SampleSending<Unit>(), PasswordForm {
        override val current = TextFieldState()
        override val new = NewPassword()

        override fun save() {
            if (!new.accepted()) return
            current.clearText()
            new.clear()
            done = Unit
        }
    }

    private inner class AccountLeaves : SampleSending<Unit>(), AccountDeletion {
        override val password = TextFieldState()

        override fun delete() = onQuit()
    }
}
