package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.AttemptLimiter
import fr.candelaresi.serelina.app.auth.unauthenticated
import fr.candelaresi.serelina.app.household.Joining.joinByInvitation
import fr.candelaresi.serelina.contract.InvitationInspectResponse
import fr.candelaresi.serelina.contract.InvitationTokenRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.domain.household.JoinRefusal
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.household.findInvitationByToken
import fr.candelaresi.serelina.persistence.household.listPersons
import java.time.Clock
import java.time.Instant

/**
 * Le côté de la personne invitée (B-105 ; écran H7.8) : voir l'invitation avant de créer son compte,
 * puis l'accepter une fois connectée. La création de compte avec une invitation passe par
 * `POST /auth/signup` (`invitationToken`) et le lien de confirmation ([Joining]).
 *
 * Toute invitation utilisée, annulée, expirée ou inconnue répond le même `INVITATION_INVALID`.
 * 20 liens faux par adresse IP en 15 minutes ; seuls les échecs comptent.
 */
class JoinService(
    private val database: Database,
    private val limiter: AttemptLimiter,
    private val clock: Clock,
) {
    /** `POST /invitations/inspect` : qui invite, les prénoms des enfants, le rôle, la date limite. */
    fun inspect(request: InvitationTokenRequest, clientIp: String): InvitationInspectResponse {
        val attempt = limiter.take(AttemptLimit.INVITATION_LINK_PER_IP, clientIp)
        val now = Instant.now(clock)
        val response = database.central {
            val hash = InvitationLinks.hashOf(request.token) ?: return@central null
            val found = findInvitationByToken(hash)?.takeIf { it.invitation.isPending(now) } ?: return@central null
            val invitation = found.invitation
            declare(Database.HOUSEHOLD_SETTING, invitation.householdId.value.toString())
            InvitationInspectResponse(
                inviterName = found.inviterName,
                // Un enfant à venir sans prénom n'a pas de nom à montrer (B-106).
                childrenNames = listPersons(invitation.householdId, childrenOnly = true).mapNotNull { it.displayName },
                role = invitation.role.code,
                expiresAt = invitation.expiresAt.toString(),
            )
        } ?: throw invitationInvalid()
        limiter.forgive(attempt)
        return response
    }

    /** `POST /invitations/accept` : le compte connecté rejoint le foyer avec le rôle de l'invitation. */
    fun accept(accountId: AccountId, request: InvitationTokenRequest, clientIp: String) {
        val attempt = limiter.take(AttemptLimit.INVITATION_LINK_PER_IP, clientIp)
        val now = Instant.now(clock)
        val outcome = database.central {
            val account = findAccount(accountId) ?: throw unauthenticated()
            val hash = InvitationLinks.hashOf(request.token) ?: return@central Joining.Outcome.Invalid
            joinByInvitation(accountId, account.displayName, hash, now)
        }
        when (outcome) {
            Joining.Outcome.Invalid -> throw invitationInvalid()
            is Joining.Outcome.Refused -> {
                limiter.forgive(attempt)
                throw when (outcome.reason) {
                    JoinRefusal.ALREADY_MEMBER -> alreadyMember()
                    JoinRefusal.CURRENT_HOUSEHOLD_NOT_EMPTY -> alreadyInHousehold()
                }
            }
            is Joining.Outcome.Joined -> {
                limiter.forgive(attempt)
                logJoined(outcome)
            }
        }
    }
}
