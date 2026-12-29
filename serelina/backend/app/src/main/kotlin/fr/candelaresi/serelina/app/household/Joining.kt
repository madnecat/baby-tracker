package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.unauthenticated
import fr.candelaresi.serelina.app.live.householdChanged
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
import fr.candelaresi.serelina.persistence.account.findAccount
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
     *
     * Les deux foyers sont verrouillés (`FOR UPDATE`) avant toute vérification, toujours dans le même ordre
     * (par identifiant) pour que deux acceptations croisées ne s'attendent pas l'une l'autre : personne ne
     * peut rejoindre l'ancien foyer, ni y noter quelque chose, entre « il est vide » et sa suppression. Deux
     * acceptations simultanées du même compte passent l'une après l'autre ; la seconde voit le nouveau foyer.
     */
    fun JdbcTransaction.joinByInvitation(accountId: AccountId, tokenHash: String, now: Instant): Outcome {
        val invitation = findInvitationByToken(tokenHash)?.invitation?.takeIf { it.isPending(now) } ?: return Outcome.Invalid
        val target = invitation.householdId
        val seen = findMembership(accountId)?.householdId
        val locked = listOfNotNull(seen, target).distinct().sortedBy { it.value }
        for (id in locked) {
            declare(Database.HOUSEHOLD_SETTING, id.value.toString())
            lockHousehold(id)
        }
        // Relu sous les verrous : une autre acceptation du même compte a pu passer juste avant.
        val current = findMembership(accountId)?.householdId
        if (current != null && current !in locked) return Outcome.Refused(JoinRefusal.CURRENT_HOUSEHOLD_NOT_EMPTY)
        val usage = current?.takeIf { it != target }?.let {
            declare(Database.HOUSEHOLD_SETTING, it.value.toString())
            householdUsage(it, accountId)
        }
        invitation.joinRefusal(current, usage)?.let { return Outcome.Refused(it) }

        declare(Database.HOUSEHOLD_SETTING, target.value.toString())
        val role = consumeInvitation(target, tokenHash, accountId, now) ?: return Outcome.Invalid
        if (current != null) {
            declare(Database.HOUSEHOLD_SETTING, current.value.toString())
            deleteHousehold(current)
            declare(Database.HOUSEHOLD_SETTING, target.value.toString())
        }
        // Le prénom est lu sous les verrous : un `PATCH /me` au même moment (B-113) est déjà pris en compte.
        val displayName = (findAccount(accountId) ?: throw unauthenticated()).displayName
        insertMembership(target, accountId, role, displayName, now)
        // L'écran Foyer des parents montre le nouveau membre (temps réel, B-107).
        householdChanged(target, parentsOnly = true)
        return Outcome.Joined(target, role)
    }

    /**
     * L'adresse de [account] vient d'être confirmée : il rejoint le foyer de l'invitation notée à
     * l'inscription si elle est encore valable, sinon il reçoit son propre foyer (avec [timezone]).
     * Rien s'il a déjà un foyer. Le foyer rejoint, s'il y en a un, pour le log.
     * [useInvitation] faux (mot de passe oublié) : l'invitation est effacée sans servir. Ce lien prouve l'adresse,
     * pas que cette personne a fait l'inscription ; elle peut toujours accepter l'invitation une fois connectée.
     * (Le choix « invitation sinon son propre foyer » est une règle métier : à porter dans `domain` par P-09.)
     */
    fun JdbcTransaction.settleVerifiedAccount(account: Account, timezone: HouseholdTimezone, now: Instant, useInvitation: Boolean): Outcome.Joined? {
        val pending = takePendingInvitation(account.id)?.takeIf { useInvitation }
        if (findMembership(account.id) != null) return null
        val joined = pending?.let { joinByInvitation(account.id, it, now) as? Outcome.Joined }
        if (joined == null) createHouseholdForParent(account.id, account.displayName, timezone, now)
        return joined
    }
}

/** `household.joined`, avec le foyer et le rôle (après le commit : accepter, confirmer l'adresse). */
internal fun logJoined(joined: Joining.Outcome.Joined) {
    AppLog.info(LogEvent.HOUSEHOLD_JOINED, LogField.HOUSEHOLD_ID to joined.householdId.value, LogField.ROLE to joined.role.code)
}
