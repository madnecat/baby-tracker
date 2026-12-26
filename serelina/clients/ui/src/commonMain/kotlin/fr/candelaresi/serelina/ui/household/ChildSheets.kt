package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.ui.child.BirthChoice
import fr.candelaresi.serelina.ui.child.ChildForm
import fr.candelaresi.serelina.ui.child.NAME_MAX_LENGTH
import fr.candelaresi.serelina.ui.components.DayWheel
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.main.isExpected
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.child_birth_date
import fr.candelaresi.serelina.ui.resources.child_due_date
import fr.candelaresi.serelina.ui.resources.child_name
import fr.candelaresi.serelina.ui.resources.child_name_optional
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Le prénom d'un enfant. Facultatif avant la naissance : vide, il s'efface. */
@Composable
internal fun ChildNameSheet(child: MePerson, form: ProfileForm, close: () -> Unit) {
    OwnsSending(form)
    OnDone(form) { close() }
    val name = rememberTextFieldState(child.displayName.orEmpty())
    val typed = name.text.toString().trim()
    TextField(
        name,
        stringResource(if (child.isExpected) Res.string.child_name_optional else Res.string.child_name),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Done),
    )
    SaveButton(
        form,
        { if (typed == child.displayName.orEmpty()) close() else form.change(child.id, UpdateChildRequest(displayName = typed)) },
        enabled = typed.length <= NAME_MAX_LENGTH && (child.isExpected || typed.isNotEmpty()),
    )
}

/** La date de naissance, ou la date prévue. */
@Composable
internal fun ChildDateSheet(child: MePerson, form: ProfileForm, close: () -> Unit) {
    OwnsSending(form)
    OnDone(form) { close() }
    val today = LocalHouseholdClock.current.today()
    val known = (child.birthDate ?: child.dueDate)?.let(LocalDate::parse) ?: today
    var date by rememberSerializable(stateSerializer = LocalDate.serializer()) { mutableStateOf(known) }
    val range = ChildForm.wheelRange(if (child.isExpected) BirthChoice.Expected else BirthChoice.Other, today)
    val label = stringResource(if (child.isExpected) Res.string.child_due_date else Res.string.child_birth_date)
    // Un grand frère de six ans, ou un terme dépassé : la date connue reste sur la roue.
    DayWheel(date, minOf(range.start, known)..maxOf(range.endInclusive, known), label) { date = it }
    SaveButton(form, {
        val iso = date.toString()
        when {
            date == known -> close()
            child.isExpected -> form.change(child.id, UpdateChildRequest(dueDate = iso))
            else -> form.change(child.id, UpdateChildRequest(birthDate = iso))
        }
    })
}
