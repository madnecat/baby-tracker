package fr.candelaresi.serelina.ui.account

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.Spinner
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.flow.FlowIntro
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.flowProblemText
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_retry
import fr.candelaresi.serelina.ui.resources.ic_eye
import fr.candelaresi.serelina.ui.resources.ic_eye_off
import fr.candelaresi.serelina.ui.resources.new_password_for
import fr.candelaresi.serelina.ui.resources.new_password_hide
import fr.candelaresi.serelina.ui.resources.new_password_save
import fr.candelaresi.serelina.ui.resources.new_password_show
import fr.candelaresi.serelina.ui.resources.new_password_title
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** « Nouveau mot de passe » (planche H7.13), qui devient « Lien expiré » (H7.15) quand le lien ne vaut plus. */
@Composable
internal fun NewPasswordScreen(model: NewPasswordModel, onBack: () -> Unit, onChanged: () -> Unit, onNewLink: () -> Unit) {
    OnDone(model) { onChanged() }
    // Revenir couperait l'appel, alors que le serveur a peut-être déjà changé le mot de passe.
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = model.sending) {}
    Crossfade(model.expired) { expired ->
        if (expired) LinkExpiredScreen(onBack, onNewLink) else NewPasswordForm(model, onBack)
    }
}

@Composable
private fun NewPasswordForm(model: NewPasswordModel, onBack: () -> Unit) {
    val link = model.link
    val email = (link as? ApiResult.Success)?.value?.email
    val filled = email != null && model.password.state.text.isNotEmpty()
    val submit = { if (filled) model.save() }
    var revealed by rememberSaveable { mutableStateOf(false) }

    FlowScreen(
        stringResource(Res.string.new_password_title),
        { if (!model.sending) onBack() },
        footer = {
            when {
                email != null -> PrimaryButton(
                    stringResource(Res.string.new_password_save), submit, Modifier.fillMaxWidth(), enabled = filled, busy = model.sending,
                )
                link != null -> PrimaryButton(stringResource(Res.string.flow_retry), model::inspect, Modifier.fillMaxWidth())
            }
        },
    ) {
        Column(Modifier.fillMaxWidth().animateContentSize(), Arrangement.spacedBy(Space.m)) {
            if (link == null) Box(Modifier.fillMaxWidth().padding(top = Space.xl), Alignment.Center) { Spinner() }
            link?.problem?.let { ProblemNote(flowProblemText(it)) }
            if (email != null) {
                FlowIntro(stringResource(Res.string.new_password_for, email))
                NewPasswordField(
                    model.password.state,
                    stringResource(Res.string.new_password_title),
                    refused = model.password.triedTooShort || model.refusal == ErrorCode.PASSWORD_TOO_SHORT,
                    revealed = revealed,
                    imeAction = ImeAction.Go,
                    onKeyboardAction = { submit() },
                )
                // Décalé de sa marge : l'icône s'aligne sur le champ.
                TextAction(
                    stringResource(if (revealed) Res.string.new_password_hide else Res.string.new_password_show),
                    { revealed = !revealed },
                    Modifier.offset(x = -Space.s),
                    icon = if (revealed) Res.drawable.ic_eye_off else Res.drawable.ic_eye,
                )
                model.problem?.takeIf { model.refusal != ErrorCode.PASSWORD_TOO_SHORT }?.let { ProblemNote(flowProblemText(it)) }
            }
        }
    }
}
