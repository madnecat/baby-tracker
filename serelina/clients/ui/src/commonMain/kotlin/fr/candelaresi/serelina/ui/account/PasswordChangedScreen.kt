package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.changed_continue
import fr.candelaresi.serelina.ui.resources.changed_detail
import fr.candelaresi.serelina.ui.resources.changed_message
import fr.candelaresi.serelina.ui.resources.changed_title
import fr.candelaresi.serelina.ui.resources.ic_check
import org.jetbrains.compose.resources.stringResource

/** « Mot de passe modifié » (planche H7.14). */
@Composable
internal fun PasswordChangedScreen(onContinue: () -> Unit) = FlowScreen(
    stringResource(Res.string.changed_title),
    footer = { PrimaryButton(stringResource(Res.string.changed_continue), onContinue, Modifier.fillMaxWidth()) },
) {
    FlowMessage(
        Res.drawable.ic_check,
        AnnotatedString(stringResource(Res.string.changed_message)),
        stringResource(Res.string.changed_detail),
    )
}
