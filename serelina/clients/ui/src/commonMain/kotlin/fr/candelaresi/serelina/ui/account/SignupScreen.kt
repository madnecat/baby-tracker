package fr.candelaresi.serelina.ui.account

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.components.Checkbox
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextField
import fr.candelaresi.serelina.ui.flow.FlowIntro
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.platform.currentLanguage
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.confirm_title
import fr.candelaresi.serelina.ui.resources.field_password
import fr.candelaresi.serelina.ui.resources.signup_consent_required
import fr.candelaresi.serelina.ui.resources.signup_email_wrong
import fr.candelaresi.serelina.ui.resources.signup_health
import fr.candelaresi.serelina.ui.resources.signup_intro
import fr.candelaresi.serelina.ui.resources.signup_name
import fr.candelaresi.serelina.ui.resources.signup_name_wrong
import fr.candelaresi.serelina.ui.resources.signup_privacy
import fr.candelaresi.serelina.ui.resources.signup_submit
import fr.candelaresi.serelina.ui.resources.signup_terms
import fr.candelaresi.serelina.ui.resources.signup_terms_link
import fr.candelaresi.serelina.ui.resources.signup_title
import fr.candelaresi.serelina.ui.resources.signup_too_many
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.welcome.AppLanguage
import org.jetbrains.compose.resources.stringResource

/** « Le compte » (planche H7.2). */
@Composable
internal fun SignupScreen(initialEmail: String, model: SignupModel, onBack: () -> Unit, onSent: (String) -> Unit) {
    val name = rememberTextFieldState()
    val email = rememberTextFieldState(initialEmail)
    var health by rememberSaveable { mutableStateOf(false) }
    var terms by rememberSaveable { mutableStateOf(false) }
    val language = AppLanguage.of(currentLanguage()).code
    val filled = name.text.isNotBlank() && email.text.isNotBlank() && model.password.text.isNotEmpty() && health && terms
    val submit = {
        if (filled) model.signup(name.text.toString(), email.text.toString(), language, health, terms)
    }
    val invalid = (model.problem as? ApiProblem.Refused)?.takeIf { it.code == ErrorCode.VALIDATION_FAILED }?.field
    OnDone(model, onSent)

    FlowScreen(
        stringResource(Res.string.signup_title),
        onBack,
        footer = {
            PrimaryButton(stringResource(Res.string.signup_submit), submit, Modifier.fillMaxWidth(), enabled = filled, busy = model.sending)
        },
    ) {
        FlowIntro(stringResource(Res.string.signup_intro))
        TextField(
            name,
            stringResource(Res.string.signup_name),
            error = stringResource(Res.string.signup_name_wrong).takeIf { invalid == "displayName" },
            content = ContentType.PersonFirstName,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
        )
        EmailField(email, ImeAction.Next, error = stringResource(Res.string.signup_email_wrong).takeIf { invalid == "email" })
        NewPasswordField(
            model.password,
            stringResource(Res.string.field_password),
            refused = model.triedTooShort || model.refusal == ErrorCode.PASSWORD_TOO_SHORT,
            imeAction = ImeAction.Go,
            onKeyboardAction = { submit() },
        )
        Consents(health, { health = it }, terms, { terms = it })
        SignupProblem(model, onConfirmEmail = { onSent(email.text.toString().trim()) })
    }
}

/** Les deux cases, jamais pré-cochées. */
@Composable
private fun Consents(health: Boolean, onHealth: (Boolean) -> Unit, terms: Boolean, onTerms: (Boolean) -> Unit) = Column {
    val privacy = stringResource(Res.string.signup_privacy)
    val conditions = stringResource(Res.string.signup_terms_link)
    Checkbox(
        linked(stringResource(Res.string.signup_health, privacy), privacy, PRIVACY_URL),
        health,
        onHealth,
        Modifier.fillMaxWidth(),
        longText = true,
    )
    Checkbox(
        linked(stringResource(Res.string.signup_terms, conditions), conditions, TERMS_URL),
        terms,
        onTerms,
        Modifier.fillMaxWidth(),
        longText = true,
    )
}

/** Ce qui a empêché l'envoi et n'est pas écrit sous un champ. */
@Composable
private fun SignupProblem(model: SignupModel, onConfirmEmail: () -> Unit) = Column(
    Modifier.animateContentSize(),
    Arrangement.spacedBy(Space.m),
) {
    val problem = model.problem ?: return@Column
    val field = (problem as? ApiProblem.Refused)?.field
    when {
        model.refusal == ErrorCode.PASSWORD_TOO_SHORT -> Unit
        model.refusal == ErrorCode.VALIDATION_FAILED && (field == "email" || field == "displayName") -> Unit
        model.refusal == ErrorCode.CONSENT_REQUIRED -> ProblemNote(stringResource(Res.string.signup_consent_required))
        model.refusal == ErrorCode.TOO_MANY_ATTEMPTS -> {
            ProblemNote(stringResource(Res.string.signup_too_many))
            SecondaryButton(stringResource(Res.string.confirm_title), onConfirmEmail, Modifier.fillMaxWidth())
        }
        else -> ProblemNote(accountProblemText(problem))
    }
}
