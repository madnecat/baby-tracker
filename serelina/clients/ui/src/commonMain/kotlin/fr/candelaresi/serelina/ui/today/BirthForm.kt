package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.child.BirthChoice
import fr.candelaresi.serelina.ui.child.BirthDateFields
import fr.candelaresi.serelina.ui.child.ChildForm
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.child.SexChoice
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.birth_note
import fr.candelaresi.serelina.ui.resources.birth_save
import fr.candelaresi.serelina.ui.resources.child_name
import fr.candelaresi.serelina.ui.resources.child_sex
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Ce que montre la feuille pendant et après l'envoi. */
@Immutable
internal class BirthSending(val sending: Boolean = false, val problem: ApiProblem? = null)

/** « La naissance » (planche H7.10) : la date, le prénom, le sexe. [name] et [sex] : ceux donnés avant la naissance. */
@Composable
internal fun BirthForm(name: String, sex: ChildSex, today: LocalDate, state: BirthSending, onSave: (ChildForm, String) -> Unit) {
    val nameField = rememberTextFieldState(name)
    var form by rememberSaveable(stateSaver = ChildForm.Saver) { mutableStateOf(ChildForm(sex = sex).choose(BirthChoice.Today, today)) }
    val typed = nameField.text.toString()
    BirthDateFields(form, today, born = true) { form = it }
    TextField(
        nameField,
        stringResource(Res.string.child_name),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Done),
    )
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        GroupName(stringResource(Res.string.child_sex))
        SexChoice(form.sex, phone = true) { form = form.copy(sex = it) }
    }
    InfoNote(stringResource(Res.string.birth_note), icon = Res.drawable.ic_info)
    RefusedNote(state.problem)
    PrimaryButton(
        stringResource(Res.string.birth_save),
        { onSave(form, typed) },
        Modifier.fillMaxWidth(),
        enabled = form.draft(typed) != null,
        busy = state.sending,
    )
}
