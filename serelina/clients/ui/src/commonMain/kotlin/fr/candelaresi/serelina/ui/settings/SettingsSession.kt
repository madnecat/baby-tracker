package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import fr.candelaresi.serelina.ui.account.EmailResend
import fr.candelaresi.serelina.ui.account.NewPassword
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.DeviceFile
import fr.candelaresi.serelina.ui.theme.ThemeChoice
import fr.candelaresi.serelina.ui.units.Units
import kotlinx.serialization.json.Json

/** Les Réglages : le compte, et ce qu'on y change. Vient du serveur, ou de la page de démonstration. */
internal class SettingsSession(
    val account: Account,
    val preferences: Preferences,
    val nightRange: HouseholdForm,
    val timeZone: HouseholdForm,
    val name: NameForm,
    val logout: AccountAction,
    val logoutOthers: AccountAction,
    val export: HouseholdExport,
    val passwordReset: PasswordReset,
    /** Pour l'écran qui l'ouvre, et tant qu'il reste ouvert : un mot de passe tapé ne se garde pas. */
    val password: @Composable () -> PasswordForm,
    val deletion: @Composable () -> AccountDeletion,
    /** La version du serveur, demandée à l'ouverture d'« À propos » ; `null` sans réponse. */
    val serverVersion: @Composable () -> String?,
    /** Dans une version de test seulement. */
    val tests: List<TestChoice> = emptyList(),
)

/** Le compte connecté. [healthConsentAt] : quand il a accepté que ses données de santé soient gardées. */
internal class Account(val name: String, val email: String, val healthConsentAt: String?)

/** Ce que le compte choisit pour lui, sur tous ses appareils. Chaque choix s'applique tout de suite. */
internal interface Preferences {
    val theme: ThemeChoice
    val units: Units

    /** Pourquoi le dernier choix n'est pas passé. L'ancien est revenu. */
    val problem: ApiProblem?

    fun choose(theme: ThemeChoice)

    fun choose(units: Units)

    fun choose(language: AppLanguage)

    /** Un écran s'ouvre : l'échec d'une visite précédente ne le concerne pas. */
    fun opened()
}

/** Change le foyer : la plage de nuit, ou le fuseau. */
internal interface HouseholdForm : Sending<Unit> {
    fun change(changes: UpdateHouseholdRequest)
}

/** Le prénom du compte. */
internal interface NameForm : Sending<Unit> {
    fun rename(name: String)
}

/** Une action sans rien à remplir : se déconnecter, déconnecter ses autres appareils. */
internal interface AccountAction : Sending<Unit> {
    fun run()
}

/** Tout le foyer dans un fichier. [format] : celui qu'on prépare. */
internal interface HouseholdExport : Sending<DeviceFile> {
    val format: ExportFormat?

    fun export(format: ExportFormat)
}

internal enum class ExportFormat(val code: String, val extension: String, val mimeType: String) {
    Csv("csv", "zip", "application/zip"),
    Json("json", "json", "application/json"),
}

/** « Mot de passe oublié ? » d'un compte connecté : le lien part à son adresse. */
internal interface PasswordReset : Sending<Unit> {
    val resend: EmailResend

    fun request()
}

/** Changer de mot de passe. */
internal interface PasswordForm : Sending<Unit> {
    val current: TextFieldState
    val new: NewPassword

    fun save()
}

/** Supprimer le compte, avec le mot de passe pour confirmer. */
internal interface AccountDeletion : Sending<Unit> {
    val password: TextFieldState

    fun delete()
}

/** Un réglage pour essayer l'app. [resetsTabs] : il retire peut-être l'onglet affiché. Ses textes ne se traduisent pas. */
internal class TestChoice(val label: String, val options: List<String>, val selected: Int, val resetsTabs: Boolean = false, val onSelect: (Int) -> Unit)
