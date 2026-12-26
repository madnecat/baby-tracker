package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.flow.ProblemNote
import fr.candelaresi.serelina.ui.flow.flowProblemText
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.flow_retry
import fr.candelaresi.serelina.ui.resources.ic_check
import fr.candelaresi.serelina.ui.resources.ic_copy
import fr.candelaresi.serelina.ui.resources.ic_share
import fr.candelaresi.serelina.ui.resources.invite_copied
import fr.candelaresi.serelina.ui.resources.invite_copy
import fr.candelaresi.serelina.ui.resources.invite_message
import fr.candelaresi.serelina.ui.resources.invite_role_caregiver
import fr.candelaresi.serelina.ui.resources.invite_role_parent
import fr.candelaresi.serelina.ui.resources.invite_share
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

// Les morceaux d'une invitation, communs aux premiers pas (planche H7.6) et au Foyer (planche H5.2).

/** « Parent » ou « Aidant ». Changer refait l'invitation. */
@Composable
internal fun InviteRoles(model: Inviting) = SegmentedControl(
    listOf(stringResource(Res.string.invite_role_parent), stringResource(Res.string.invite_role_caregiver)),
    model.role.ordinal,
    { model.choose(InviteRole.entries[it]) },
    Modifier.fillMaxWidth(),
    fill = true,
)

/** Le QR code et sa [legend], ou ce qui a empêché de le créer. */
@Composable
internal fun InviteResult(model: Inviting, legend: @Composable () -> Unit) = Column(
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
        legend()
    }
}

/**
 * « Partager le lien », ou « Copier » là où le partage n'existe pas. [inviter] : le nom de qui invite, dans le message.
 * [shared] : le dernier lien partagé ou copié.
 */
@Composable
internal fun ShareInvitation(model: Inviting, device: Device, inviter: String, shared: String?, onShared: (String) -> Unit) {
    val url = model.invitation?.url
    // Dans la langue de l'app. Jamais le nom de l'enfant : le message peut partir n'importe où.
    val message = stringResource(Res.string.invite_message, inviter, url.orEmpty())
    val copied = url != null && url == shared
    PrimaryButton(
        stringResource(
            when {
                device.canShare -> Res.string.invite_share
                copied -> Res.string.invite_copied
                else -> Res.string.invite_copy
            },
        ),
        {
            if (url != null) {
                if (device.canShare) device.share(message) else device.copy(url)
                onShared(url)
                model.keepShared()
            }
        },
        Modifier.fillMaxWidth(),
        enabled = model.problem == null,
        icon = when {
            device.canShare -> Res.drawable.ic_share
            copied -> Res.drawable.ic_check
            else -> Res.drawable.ic_copy
        },
        // Pas désactivé pendant l'attente : il clignoterait à chaque changement de rôle.
        busy = url == null && model.problem == null,
    )
}
