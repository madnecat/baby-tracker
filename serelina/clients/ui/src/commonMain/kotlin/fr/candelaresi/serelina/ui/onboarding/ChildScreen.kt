package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.flow.FlowAction
import fr.candelaresi.serelina.ui.flow.FlowIntro
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.FlowStep
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.child_boy
import fr.candelaresi.serelina.ui.resources.child_girl
import fr.candelaresi.serelina.ui.resources.child_intro
import fr.candelaresi.serelina.ui.resources.child_name
import fr.candelaresi.serelina.ui.resources.child_name_hint
import fr.candelaresi.serelina.ui.resources.child_name_optional
import fr.candelaresi.serelina.ui.resources.child_sex
import fr.candelaresi.serelina.ui.resources.child_sex_hint
import fr.candelaresi.serelina.ui.resources.child_title
import fr.candelaresi.serelina.ui.resources.child_unspecified
import fr.candelaresi.serelina.ui.resources.flow_continue
import fr.candelaresi.serelina.ui.resources.flow_skip
import fr.candelaresi.serelina.ui.theme.Serelina
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/**
 * « L'enfant » (planches H7.4 et H7.4 bis). Rien n'est envoyé d'ici : [onContinue] reçoit la saisie, et l'enfant est créé
 * à la fin de l'écran suivant.
 */
@Composable
internal fun ChildScreen(today: LocalDate, known: List<String>, firstSteps: Boolean, onBack: () -> Unit, onSkip: () -> Unit, onContinue: (ChildDraft) -> Unit) = BoxWithConstraints {
    // Sur une fenêtre plus large, les planches H10.13 et H10.22 détaillent le prénom et étirent le choix du sexe.
    val phone = WindowClass.of(maxWidth) == WindowClass.Compact
    val name = rememberTextFieldState()
    var form by rememberSaveable(stateSaver = ChildForm.Saver) { mutableStateOf(ChildForm()) }
    // Ceux d'avant la saisie, même si on revient ici après un envoi sans réponse.
    val knownAtStart = rememberSaveable { known }
    val draft = form.draft(name.text.toString())?.copy(known = knownAtStart)

    FlowScreen(
        stringResource(Res.string.child_title),
        onBack,
        action = if (firstSteps) FlowAction(stringResource(Res.string.flow_skip), onSkip) else null,
        step = FlowStep.Child.takeIf { firstSteps },
        footer = {
            PrimaryButton(
                stringResource(Res.string.flow_continue),
                { draft?.let(onContinue) },
                Modifier.fillMaxWidth(),
                enabled = draft != null,
            )
        },
    ) {
        FlowIntro(stringResource(Res.string.child_intro))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TextField(
                name,
                stringResource(if (phone && form.expected) Res.string.child_name_optional else Res.string.child_name),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, autoCorrectEnabled = false, imeAction = ImeAction.Done),
            )
            if (!phone) Text(stringResource(Res.string.child_name_hint), color = Serelina.colors.text2, style = Serelina.type.label)
        }
        BirthDateFields(form, today) { form = it }
        GroupName(stringResource(Res.string.child_sex))
        SexChoice(form.sex, phone) { form = form.copy(sex = it) }
        Text(stringResource(Res.string.child_sex_hint), color = Serelina.colors.text2, style = Serelina.type.label)
    }
}

/** « Fille », « Garçon », « Non précisé ». [phone] : en pastilles ; plus large, un seul contrôle étiré. */
@Composable
internal fun SexChoice(sex: ChildSex, phone: Boolean, onChange: (ChildSex) -> Unit) {
    val labels = listOf(
        stringResource(Res.string.child_girl),
        stringResource(Res.string.child_boy),
        stringResource(Res.string.child_unspecified),
    )
    val choose = { index: Int -> onChange(ChildSex.entries[index]) }
    if (phone) SingleChoiceChips(labels, sex.ordinal, choose)
    else SegmentedControl(labels, sex.ordinal, choose, Modifier.fillMaxWidth(), fill = true)
}
