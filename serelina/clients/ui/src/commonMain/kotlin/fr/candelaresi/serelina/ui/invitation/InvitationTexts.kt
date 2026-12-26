package fr.candelaresi.serelina.ui.invitation

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.AnnotatedString
import fr.candelaresi.serelina.contract.InvitationInspectResponse
import fr.candelaresi.serelina.ui.flow.emphasized
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.invitation_children
import fr.candelaresi.serelina.ui.resources.invitation_from
import fr.candelaresi.serelina.ui.resources.invitation_from_children
import fr.candelaresi.serelina.ui.resources.invitation_plain
import fr.candelaresi.serelina.ui.text.listText
import fr.candelaresi.serelina.ui.text.ofName
import kotlin.math.ceil
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** Les jours qui restent avant [expiresAt] (un instant ISO), un au moins. `null` : illisible. */
internal fun daysLeft(expiresAt: String, now: Instant): Int? {
    val end = runCatching { Instant.parse(expiresAt) }.getOrNull() ?: return null
    // Un jour entamé compte : une invitation toute neuve a bien 7 jours.
    return ceil((end - now) / 1.days).toInt().coerceAtLeast(1)
}

/** La phrase de l'invitation, les prénoms en gras. */
@Composable
internal fun invitationSentence(invitation: InvitationInspectResponse): AnnotatedString {
    val inviter = invitation.inviterName
    val children = invitation.childrenNames
    val household = if (children.isEmpty()) null else ofName(listText(children))
    val text = when {
        inviter != null && household != null -> stringResource(Res.string.invitation_from_children, inviter, household)
        inviter != null -> stringResource(Res.string.invitation_from, inviter)
        household != null -> stringResource(Res.string.invitation_children, household)
        else -> stringResource(Res.string.invitation_plain)
    }
    return emphasized(text, *(listOfNotNull(inviter) + children).toTypedArray())
}
