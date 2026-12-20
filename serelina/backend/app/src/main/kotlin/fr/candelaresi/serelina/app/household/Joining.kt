package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.domain.household.JoinRefusal
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.account.takePendingInvitation
import fr.candelaresi.serelina.persistence.household.consumeInvitation
import fr.candelaresi.serelina.persistence.household.createHouseholdForParent
import fr.candelaresi.serelina.persistence.household.deleteHousehold
import fr.candelaresi.serelina.persistence.household.findInvitationByToken
import fr.candelaresi.serelina.persistence.household.findMembership
import fr.candelaresi.serelina.persistence.household.householdUsage
import fr.candelaresi.serelina.persistence.household.insertMembership
import fr.candelaresi.serelina.persistence.household.lockHousehold
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant

/**
 * Rejoindre un foyer par une invitation, et trouver son foyer quand l'adresse vient d'être confirmée
 * (B-105). Un seul endroit, pour `POST /invitations/accept`, le lien de confirmation (B-103) et le lien
 * du mot de passe oublié qui confirme l'adresse (B-104).
 *
 * Ces fonctions tournent dans la transaction de l'appelant (`Database.central`), et y déclarent tour à
 * tour les foyers concernés (règle par ligne, V003). Rien ne s'écrit avant que l'invitation soit utilisée :
 * un refus ne laisse aucune trace.
 */
internal object Joining {
    sealed interface Outcome {
        data class Joined(val householdId: HouseholdId, val role: Role) : Outcome
        data class Refused(val reason: JoinRefusal) : Outcome
        /** Lien inconnu, utilisé, annulé ou expiré. */
        data object Invalid : Outcome
    }

    /**
     * [accountId] rejoint le foyer de l'invitation [tokenHash] avec son rôle. Son foyer actuel, s'il est
     * vide, est supprimé ; sinon `CURRENT_HOUSEHOLD_NOT_EMPTY` (un foyer par compte en v1.0).
     */
    fun JdbcTransaction.joinByInvitation(accountId: AccountId, displayName: String, tokenHash: String, now: Instant): Outcome {
        val invitation = findInvitationByToken(tokenHash)?.invitation?.takeIf { it.isPending(now) } ?: return Outcome.Invalid
        val current = findMembership(accountId)?.householdId
        val usage = current?.takeIf { it != invitation.householdId }?.let {
            declare(Database.HOUSEHOLD_SETTING, it.value.toString())
            householdUsage(it, accountId)
        }
        invitation.joinRefusal(current, usage)?.let { return Outcome.Refused(it) }

        val target = invitation.householdId
        declare(Database.HOUSEHOLD_SETTING, target.value.toString())
        lockHousehold(target)
        val role = consumeInvitation(target, tokenHash, accountId, now) ?: return Outcome.Invalid
        if (current != null) {
            declare(Database.HOUSEHOLD_SETTING, current.value.toString())
            deleteHousehold(current)
            declare(Database.HOUSEHOLD_SETTING, target.value.toString())
        }
        insertMembership(target, accountId, role, displayName, now)
        return Outcome.Joined(target, role)
    }

    /**
     * L'adresse de [account] vient d'être confirmée : il rejoint le foyer de l'invitation notée à
     * l'inscription si elle est encore valable, sinon il reçoit son propre foyer (avec [timezone]).
     * Rien s'il a déjà un foyer. Le foyer rejoint, s'il y en a un, pour le log.
     */
    fun JdbcTransaction.settleVerifiedAccount(account: Account, timezone: HouseholdTimezone, now: Instant): Outcome.Joined? {
        val pending = takePendingInvitation(account.id)
        if (findMembership(account.id) != null) return null
        val joined = pending?.let { joinByInvitation(account.id, account.displayName, it, now) as? Outcome.Joined }
        if (joined == null) createHouseholdForParent(account.id, account.displayName, timezone, now)
        return joined
    }
}

/** `household.joined`, avec le foyer et le rôle (après le commit : accepter, confirmer l'adresse). */
internal fun logJoined(joined: Joining.Outcome.Joined) {
    AppLog.info(LogEvent.HOUSEHOLD_JOINED, LogField.HOUSEHOLD_ID to joined.householdId.value, LogField.ROLE to joined.role.code)
}
