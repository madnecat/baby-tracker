package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.error
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.problemText
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.account_blocked
import fr.candelaresi.serelina.ui.resources.field_email
import fr.candelaresi.serelina.ui.resources.password_too_short
import org.jetbrains.compose.resources.stringResource

/** La règle du serveur (B-103). Il la vérifie toujours ; ici, elle évite un aller-retour. */
internal const val PASSWORD_MIN_LENGTH = 12

/** Le champ « E-mail », le même partout : clavier des adresses, remplissage automatique. */
@Composable
internal fun EmailField(
    state: TextFieldState,
    imeAction: ImeAction,
    error: String? = null,
    onKeyboardAction: KeyboardActionHandler? = null,
) = TextField(
    state,
    stringResource(Res.string.field_email),
    error = error,
    content = ContentType.EmailAddress,
    keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, KeyboardType.Email, imeAction),
    onKeyboardAction = onKeyboardAction,
)

/**
 * Le champ d'un nouveau mot de passe. « 12 caractères minimum » apparaît en quittant le champ, ou après un envoi
 * refusé ([refused]), et s'en va dès que le compte y est.
 */
@Composable
internal fun NewPasswordField(
    state: TextFieldState,
    label: String,
    refused: Boolean,
    revealed: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    var left by rememberSaveable { mutableStateOf(false) }
    val tooShort = state.text.length < PASSWORD_MIN_LENGTH
    TextField(
        state,
        label,
        Modifier.onFocusChanged { if (!it.hasFocus && state.text.isNotEmpty()) left = true },
        password = true,
        revealed = revealed,
        error = stringResource(Res.string.password_too_short, PASSWORD_MIN_LENGTH).takeIf { tooShort && (left || refused) },
        content = ContentType.NewPassword,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        onKeyboardAction = onKeyboardAction,
    )
}

/** Le texte d'un échec sur un écran du compte : le compte bloqué, puis les échecs communs. */
@Composable
internal fun accountProblemText(problem: ApiProblem): String =
    if ((problem as? ApiProblem.Refused)?.code == ErrorCode.ACCOUNT_BLOCKED) stringResource(Res.string.account_blocked)
    else problemText(problem)
