package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.AlertButton
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.household.hasOnlyOneParent
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.delete_caregiver
import fr.candelaresi.serelina.ui.resources.delete_final
import fr.candelaresi.serelina.ui.resources.delete_last_parent
import fr.candelaresi.serelina.ui.resources.delete_one_parent
import fr.candelaresi.serelina.ui.resources.delete_password
import fr.candelaresi.serelina.ui.resources.delete_what
import fr.candelaresi.serelina.ui.resources.export_first
import fr.candelaresi.serelina.ui.resources.ic_download
import fr.candelaresi.serelina.ui.resources.settings_delete
import fr.candelaresi.serelina.ui.text.ofName
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** « Supprimer mon compte » (planche H6.11) : ce qui part et ce qui reste, l'export d'abord, puis le mot de passe. */
@Composable
internal fun DeleteAccountScreen(place: SettingsPlace, form: AccountDeletion) {
    val answer by place.household.reader.household.collectAsStateWithLifecycle()
    // Le dernier parent emporte tout le foyer : sans la liste des membres, on ne peut pas prévenir, donc pas supprimer.
    val text = if (place.isCaregiver) Res.string.delete_caregiver
    else answer.value?.let { if (it.hasOnlyOneParent) Res.string.delete_last_parent else Res.string.delete_one_parent }
    SettingScreen(place, SettingKind.DeleteAccount) {
        Card(Modifier.fillMaxWidth()) {
            CardTitle(stringResource(Res.string.delete_what))
            if (text != null) Text(stringResource(text, ofName(place.settings.account.name)), style = Serelina.type.body)
            else if (answer.problem == null) CardHint("…")
        }
        if (text == null) RefusedNote(answer.problem, place.household.reader::retry)
        if (!place.isCaregiver) SecondaryButton(
            stringResource(Res.string.export_first),
            { place.navigator.openPanel(Panel.Export()) },
            Modifier.fillMaxWidth(),
            icon = Res.drawable.ic_download,
        )
        CurrentPasswordField(form.password, stringResource(Res.string.delete_password), form.problem.refusal, ImeAction.Done)
        Text(stringResource(Res.string.delete_final), Modifier.padding(horizontal = Space.xs), color = Serelina.colors.text, style = Serelina.type.label)
        PasswordProblem(form.problem)
        AlertButton(
            stringResource(Res.string.settings_delete),
            form::delete,
            Modifier.fillMaxWidth(),
            enabled = text != null && form.password.text.isNotEmpty(),
            busy = form.sending,
        )
        ForgottenPassword(place)
    }
}
