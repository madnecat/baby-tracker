package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.flowProblemText
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.confirm_title
import fr.candelaresi.serelina.ui.resources.field_password
import fr.candelaresi.serelina.ui.resources.ic_mail
import fr.candelaresi.serelina.ui.resources.login_forgot
import fr.candelaresi.serelina.ui.resources.password_wrong
import fr.candelaresi.serelina.ui.resources.verify_password
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** Le lien est bon, mais l'app n'a plus le mot de passe de l'inscription : elle s'est fermée, ou c'est un autre appareil. */
@Composable
internal fun ConfirmationPassword(model: VerifyEmailModel, onForgot: () -> Unit) {
    val wrong = model.typed && model.refusal == ErrorCode.INVALID_CREDENTIALS
    val problem = model.problem
    FlowScreen(
        stringResource(Res.string.confirm_title),
        footer = {
            PrimaryButton(
                stringResource(Res.string.confirm_title),
                model::verifyWithPassword,
                Modifier.fillMaxWidth(),
                enabled = model.password.text.isNotEmpty(),
                busy = model.sending,
            )
        },
    ) {
        FlowMessage(Res.drawable.ic_mail, AnnotatedString(stringResource(Res.string.verify_password)))
        TextField(
            model.password,
            stringResource(Res.string.field_password),
            password = true,
            error = stringResource(Res.string.password_wrong).takeIf { wrong },
            content = ContentType.Password,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            onKeyboardAction = { model.verifyWithPassword() },
        )
        if (problem != null && model.refusal != ErrorCode.INVALID_CREDENTIALS && model.refusedField != "password") {
            ProblemNote(flowProblemText(problem))
        }
        // Décalé de sa marge : le texte s'aligne sur le champ.
        TextAction(stringResource(Res.string.login_forgot), onForgot, Modifier.offset(x = -Space.s))
    }
}
