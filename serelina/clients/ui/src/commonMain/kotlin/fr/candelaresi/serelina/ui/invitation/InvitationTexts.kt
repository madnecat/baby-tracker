package fr.candelaresi.serelina.ui.invitation

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.AnnotatedString
import fr.candelaresi.serelina.contract.InvitationInspectResponse
import fr.candelaresi.serelina.ui.flow.emphasized
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.currentLanguage
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.invitation_children
import fr.candelaresi.serelina.ui.resources.invitation_from
import fr.candelaresi.serelina.ui.resources.invitation_from_children
import fr.candelaresi.serelina.ui.resources.invitation_names_and
import fr.candelaresi.serelina.ui.resources.invitation_plain
import kotlin.math.ceil
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** « de Léa », « d'Emma » : l'élision du français devant une voyelle ou un h. */
internal fun frenchOf(name: String): String {
    val first = name.firstOrNull()?.lowercaseChar() ?: return "de "
    // Un y suivi d'une consonne se lit comme un i (« d'Yves », mais « de Yann »).
    val elides = first in ELIDING || (first == 'y' && name.getOrNull(1)?.lowercaseChar()?.let { it !in VOWELS } == true)
    return if (elides) "d’$name" else "de $name"
}

private const val VOWELS = "aàâäeéèêëiîïoôöuùûüœæ"
private const val ELIDING = VOWELS + "h"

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
    val names = if (children.size > 1) {
        stringResource(Res.string.invitation_names_and, children.dropLast(1).joinToString(", "), children.last())
    } else {
        children.firstOrNull()
    }
    // Le français met « de » avec le prénom, l'anglais met la marque dans la phrase.
    val household = names?.let { if (currentLanguage() == AppLanguage.French.code) frenchOf(it) else it }
    val text = when {
        inviter != null && household != null -> stringResource(Res.string.invitation_from_children, inviter, household)
        inviter != null -> stringResource(Res.string.invitation_from, inviter)
        household != null -> stringResource(Res.string.invitation_children, household)
        else -> stringResource(Res.string.invitation_plain)
    }
    return emphasized(text, *(listOfNotNull(inviter) + children).toTypedArray())
}
