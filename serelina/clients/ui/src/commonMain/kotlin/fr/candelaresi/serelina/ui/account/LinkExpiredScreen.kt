package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.flow.FlowMessage
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.expired_message
import fr.candelaresi.serelina.ui.resources.expired_new_link
import fr.candelaresi.serelina.ui.resources.expired_title
import fr.candelaresi.serelina.ui.resources.ic_link_2_off
import org.jetbrains.compose.resources.stringResource

/** « Lien expiré » (planche H7.15) : le lien d'un nouveau mot de passe. */
@Composable
internal fun LinkExpiredScreen(onBack: () -> Unit, onNewLink: () -> Unit) = FlowScreen(
    stringResource(Res.string.expired_title),
    onBack,
    footer = { PrimaryButton(stringResource(Res.string.expired_new_link), onNewLink, Modifier.fillMaxWidth()) },
) {
    FlowMessage(Res.drawable.ic_link_2_off, AnnotatedString(stringResource(Res.string.expired_message)))
}
