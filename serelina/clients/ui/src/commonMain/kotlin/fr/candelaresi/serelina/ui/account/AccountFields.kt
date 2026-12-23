package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.field_email
import org.jetbrains.compose.resources.stringResource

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
