package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.password_too_short
import org.jetbrains.compose.resources.stringResource

/** La règle du serveur (B-103). Il la vérifie toujours ; ici, elle évite un aller-retour. */
internal const val PASSWORD_MIN_LENGTH = 12

/** Un nouveau mot de passe en cours de saisie. Tenu par un `ViewModel`, pas par l'état sauvegardé. */
internal class NewPassword {
    val state = TextFieldState()

    /** Un envoi a été essayé avec un mot de passe trop court : le champ le dit sans attendre qu'on le quitte. */
    var triedTooShort by mutableStateOf(false)
        private set

    /** À appeler avant l'envoi : faux s'il est trop court, et le champ le montre alors. */
    fun accepted(): Boolean {
        val longEnough = state.text.length >= PASSWORD_MIN_LENGTH
        if (!longEnough) triedTooShort = true
        return longEnough
    }

    /** Il a servi : le champ repart de zéro. */
    fun clear() {
        state.clearText()
        triedTooShort = false
    }
}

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
