package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextAlign
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.flow.FlowAction
import fr.candelaresi.serelina.ui.flow.FlowIntro
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.FlowStep
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_finish
import fr.candelaresi.serelina.ui.resources.flow_skip
import fr.candelaresi.serelina.ui.resources.invite_from_household
import fr.candelaresi.serelina.ui.resources.invite_intro
import fr.candelaresi.serelina.ui.resources.invite_role
import fr.candelaresi.serelina.ui.resources.invite_role_hint
import fr.candelaresi.serelina.ui.resources.invite_scan_hint
import fr.candelaresi.serelina.ui.resources.invite_title
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.stringResource

/**
 * « L'autre parent » (planche H7.6). Pendant les premiers pas, pas de retour : on ne revient pas créer l'enfant une
 * seconde fois. [inviter] : le nom de qui invite, dans le message partagé.
 */
@Composable
internal fun InviteScreen(
    model: Inviting,
    device: Device,
    inviter: String,
    firstSteps: Boolean,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) {
    // Le lien partagé ou copié. Un changement de rôle en fait un autre, qui reste à partager.
    var shared by rememberSaveable { mutableStateOf<String?>(null) }
    val action = stringResource(if (shared == null) Res.string.flow_skip else Res.string.flow_finish)

    FlowScreen(
        stringResource(Res.string.invite_title),
        onBack = onBack.takeUnless { firstSteps },
        action = if (firstSteps) FlowAction(action, onFinish) else null,
        step = FlowStep.Invite.takeIf { firstSteps },
        footer = {
            ShareInvitation(model, device, inviter, shared) { shared = it }
            if (firstSteps) Hint(stringResource(Res.string.invite_from_household))
        },
    ) {
        FlowIntro(stringResource(Res.string.invite_intro))
        GroupName(stringResource(Res.string.invite_role))
        InviteRoles(model)
        Text(stringResource(Res.string.invite_role_hint), color = Serelina.colors.text2, style = Serelina.type.label)
        InviteResult(model) { Hint(stringResource(Res.string.invite_scan_hint)) }
    }
}

@Composable
private fun Hint(text: String) = Text(text, color = Serelina.colors.text2, textAlign = TextAlign.Center, style = Serelina.type.label)
