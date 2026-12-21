package fr.candelaresi.serelina.app.account

import fr.candelaresi.serelina.app.live.householdChanged
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.AccountClosure
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.account.deleteAccount
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.household.createHouseholdForParent
import fr.candelaresi.serelina.persistence.household.deleteAdultPerson
import fr.candelaresi.serelina.persistence.household.deleteHousehold
import fr.candelaresi.serelina.persistence.household.deleteMembership
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.findMembership
import fr.candelaresi.serelina.persistence.household.loadHousehold
import fr.candelaresi.serelina.persistence.household.lockHousehold
import fr.candelaresi.serelina.persistence.household.revokeInvitationsBy
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant

/**
 * Supprimer un compte et régler son foyer (B-113 ; base-de-donnees.md, « Suppressions en cascade »). Un seul
 * endroit, pour `POST /me/delete` et, plus tard, la suppression par l'administration (B-114). Tourne dans la
 * transaction de l'appelant (`Database.central`) : tout part, ou rien.
 *
 * - Il reste un parent : le foyer reste, avec les saisies du compte pour les enfants (« ancien membre »). Sa
 *   fiche adulte et ses propres données de santé partent (décision de Thomas du 2026-12-21), ses invitations
 *   en attente sont annulées.
 * - C'était le dernier parent : tout le foyer part. Chaque aidant retrouve un foyer vide à lui, au même fuseau,
 *   comme un membre retiré (décision du 2026-12-20) : l'app a toujours un foyer à afficher.
 */
internal object AccountDeletion {
    /** Supprime [accountId]. Rend le foyer supprimé avec lui, ou `null` si son foyer reste. */
    fun JdbcTransaction.deleteAccountAndSettleHousehold(accountId: AccountId, now: Instant): HouseholdId? {
        val household = lockOwnHousehold(accountId)
        val ended = household?.let { id ->
            when (val closure = checkNotNull(loadHousehold(id).closeAccount(accountId))) {
                AccountClosure.HouseholdStays -> null.also { leaveHousehold(id, accountId, now) }
                is AccountClosure.HouseholdEnds -> id.also { endHousehold(id, closure.caregivers, now) }
            }
        }
        // Ses connexions du temps réel se ferment : sa session n'existe plus.
        publishLive(LiveSignal.Access(accountId))
        deleteAccount(accountId)
        return ended
    }

    /**
     * Le foyer du compte, verrouillé et déclaré. Relu sous le verrou : si le compte vient d'accepter une
     * invitation ailleurs, on recommence avec le nouveau foyer.
     */
    private tailrec fun JdbcTransaction.lockOwnHousehold(accountId: AccountId): HouseholdId? {
        val seen = findMembership(accountId)?.householdId ?: return null
        declare(Database.HOUSEHOLD_SETTING, seen.value.toString())
        lockHousehold(seen)
        return if (findMembership(accountId)?.householdId == seen) seen else lockOwnHousehold(accountId)
    }

    private fun JdbcTransaction.leaveHousehold(id: HouseholdId, accountId: AccountId, now: Instant) {
        val adult = findMembership(accountId)?.personId
        revokeInvitationsBy(id, accountId, now)
        deleteMembership(id, accountId)
        adult?.let { deleteAdultPerson(id, it) }
        householdChanged(id, parentsOnly = true)
    }

    private fun JdbcTransaction.endHousehold(id: HouseholdId, caregivers: List<AccountId>, now: Instant) {
        val timezone = checkNotNull(findHousehold(id)).timezone
        deleteHousehold(id)
        for (caregiver in caregivers) {
            // Déclare le nouveau foyer pour la suite de la transaction : l'ancien n'existe plus.
            createHouseholdForParent(caregiver, checkNotNull(findAccount(caregiver)).displayName, timezone, now)
            publishLive(LiveSignal.Access(caregiver))
        }
    }
}
