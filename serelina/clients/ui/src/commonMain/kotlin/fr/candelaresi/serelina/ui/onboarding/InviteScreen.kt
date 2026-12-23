package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.flow.FlowAction
import fr.candelaresi.serelina.ui.flow.FlowIntro
import fr.candelaresi.serelina.ui.flow.FlowScreen
import fr.candelaresi.serelina.ui.flow.FlowStep
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.flowProblemText
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_finish
import fr.candelaresi.serelina.ui.resources.flow_retry
import fr.candelaresi.serelina.ui.resources.flow_skip
import fr.candelaresi.serelina.ui.resources.ic_check
import fr.candelaresi.serelina.ui.resources.ic_copy
import fr.candelaresi.serelina.ui.resources.ic_share
import fr.candelaresi.serelina.ui.resources.invite_copied
import fr.candelaresi.serelina.ui.resources.invite_copy
import fr.candelaresi.serelina.ui.resources.invite_from_household
import fr.candelaresi.serelina.ui.resources.invite_intro
import fr.candelaresi.serelina.ui.resources.invite_message
import fr.candelaresi.serelina.ui.resources.invite_role
import fr.candelaresi.serelina.ui.resources.invite_role_caregiver
import fr.candelaresi.serelina.ui.resources.invite_role_hint
import fr.candelaresi.serelina.ui.resources.invite_role_parent
import fr.candelaresi.serelina.ui.resources.invite_scan_hint
import fr.candelaresi.serelina.ui.resources.invite_share
import fr.candelaresi.serelina.ui.resources.invite_title
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/**
 * « L'autre parent » (planche H7.6). Pendant les premiers pas, pas de retour : on ne revient pas créer l'enfant une
 * seconde fois. [inviter] : le nom de qui invite, dans le message partagé.
 */
@Composable
internal fun InviteScreen(
    model: InviteModel,
    device: Device,
    inviter: String,
    firstSteps: Boolean,
    onBack: () -> Unit,
    onFinish: () -> Unit,
) {
    // Le lien partagé ou copié. Un changement de rôle en fait un autre, qui reste à partager.
    var shared by rememberSaveable { mutableStateOf<String?>(null) }
    val url = model.invitation?.url
    // Dans la langue de l'app. Jamais le nom de l'enfant : le message peut partir n'importe où.
    val message = stringResource(Res.string.invite_message, inviter, url.orEmpty())
    val action = stringResource(if (shared == null) Res.string.flow_skip else Res.string.flow_finish)

    FlowScreen(
        stringResource(Res.string.invite_title),
        onBack = onBack.takeUnless { firstSteps },
        action = if (firstSteps) FlowAction(action, onFinish) else null,
        step = FlowStep.Invite.takeIf { firstSteps },
        footer = {
            PrimaryButton(
                stringResource(
                    when {
                        device.canShare -> Res.string.invite_share
                        url != null && url == shared -> Res.string.invite_copied
                        else -> Res.string.invite_copy
                    },
                ),
                {
                    if (url != null) {
                        if (device.canShare) device.share(message) else device.copy(url)
                        shared = url
                        model.keepShared()
                    }
                },
                Modifier.fillMaxWidth(),
                enabled = model.problem == null,
                icon = when {
                    device.canShare -> Res.drawable.ic_share
                    url != null && url == shared -> Res.drawable.ic_check
                    else -> Res.drawable.ic_copy
                },
                // Pas désactivé pendant l'attente : il clignoterait à chaque changement de rôle.
                busy = url == null && model.problem == null,
            )
            if (firstSteps) Hint(stringResource(Res.string.invite_from_household))
        },
    ) {
        FlowIntro(stringResource(Res.string.invite_intro))
        GroupName(stringResource(Res.string.invite_role))
        SegmentedControl(
            listOf(stringResource(Res.string.invite_role_parent), stringResource(Res.string.invite_role_caregiver)),
            model.role.ordinal,
            { model.choose(InviteRole.entries[it]) },
            Modifier.fillMaxWidth(),
            fill = true,
        )
        Text(stringResource(Res.string.invite_role_hint), color = Serelina.colors.text2, style = Serelina.type.label)
        InviteResult(model)
    }
}

/** Le QR code et sa légende, ou ce qui a empêché de le créer. */
@Composable
private fun InviteResult(model: InviteModel) = Column(
    Modifier.fillMaxWidth().animateContentSize(),
    Arrangement.spacedBy(Space.m),
    Alignment.CenterHorizontally,
) {
    val problem = model.problem
    if (problem != null) {
        ProblemNote(flowProblemText(problem))
        SecondaryButton(stringResource(Res.string.flow_retry), model::renew, Modifier.fillMaxWidth())
    } else {
        InviteCode(model.invitation?.url)
        Hint(stringResource(Res.string.invite_scan_hint))
    }
}

@Composable
private fun Hint(text: String) = Text(text, color = Serelina.colors.text2, textAlign = TextAlign.Center, style = Serelina.type.label)
