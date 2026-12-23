package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.onboarding.BirthChoice
import fr.candelaresi.serelina.ui.onboarding.BirthDateFields
import fr.candelaresi.serelina.ui.onboarding.ChildForm
import fr.candelaresi.serelina.ui.onboarding.ChildSex
import fr.candelaresi.serelina.ui.onboarding.GroupName
import fr.candelaresi.serelina.ui.onboarding.SexChoice
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.birth_note
import fr.candelaresi.serelina.ui.resources.birth_save
import fr.candelaresi.serelina.ui.resources.child_name
import fr.candelaresi.serelina.ui.resources.child_sex
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Ce que montre la feuille pendant et après l'envoi. */
@Immutable
internal class BirthSending(val sending: Boolean = false, val problem: ApiProblem? = null)

/** « La naissance » (planche H7.10) : le prénom, la date, le sexe. [name] et [sex] : ceux donnés avant la naissance. */
@Composable
internal fun BirthForm(name: String, sex: ChildSex, today: LocalDate, state: BirthSending, onSave: (ChildForm, String) -> Unit) {
    val nameField = rememberTextFieldState(name)
    var form by rememberSaveable(stateSaver = ChildForm.Saver) { mutableStateOf(ChildForm(sex = sex).choose(BirthChoice.Today, today)) }
    val typed = nameField.text.toString()
    TextField(
        nameField,
        stringResource(Res.string.child_name),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Done),
    )
    BirthDateFields(form, today, born = true) { form = it }
    Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
        GroupName(stringResource(Res.string.child_sex))
        SexChoice(form.sex, phone = true) { form = form.copy(sex = it) }
    }
    if (state.problem != null) InfoNote(problemText(state.problem), icon = Res.drawable.ic_info)
    Text(stringResource(Res.string.birth_note), color = Serelina.colors.text2, style = Serelina.type.label)
    PrimaryButton(
        stringResource(Res.string.birth_save),
        { onSave(form, typed) },
        Modifier.fillMaxWidth(),
        enabled = form.draft(typed) != null,
        busy = state.sending,
    )
}
