package fr.candelaresi.serelina.app.account

import fr.candelaresi.serelina.app.live.householdChanged
import fr.candelaresi.serelina.app.household.lockOwnHousehold
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.AccountClosure
import fr.candelaresi.serelina.persistence.account.deleteAccount
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.household.createHouseholdForParent
import fr.candelaresi.serelina.persistence.household.deleteHousehold
import fr.candelaresi.serelina.persistence.household.deleteMembership
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.loadHousehold
import fr.candelaresi.serelina.persistence.household.revokeInvitationsBy
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant

/** Un compte supprimé ; [endedHousehold] : le foyer parti avec lui, s'il en était le dernier parent. */
internal data class DeletedAccount(val endedHousehold: HouseholdId?)

/**
 * Supprimer un compte et régler son foyer (B-113 ; base-de-donnees.md, « Suppressions en cascade »). Un seul
 * endroit, pour `POST /me/delete` et, plus tard, la suppression par l'administration (B-114). Tourne dans la
 * transaction de l'appelant (`Database.central`) : tout part, ou rien.
 *
 * - Dans tous les cas, ses fiches adultes partent avec leurs données de santé, dans son foyer et dans ceux qu'il
 *   a quittés (décisions de Thomas du 2026-12-21) : la clé étrangère de `persons.account_id` s'en charge.
 * - Il reste un parent : le foyer reste, avec les saisies du compte pour les autres (« ancien membre »). Ses
 *   invitations en attente sont annulées.
 * - C'était le dernier parent : tout le foyer part. Chaque aidant retrouve un foyer vide à lui, au même fuseau,
 *   comme un membre retiré (décision du 2026-12-20) : l'app a toujours un foyer à afficher.
 */
internal object AccountDeletion {
    /** `null` si le compte n'existait déjà plus (deux demandes en même temps). */
    fun JdbcTransaction.deleteAccountAndSettleHousehold(accountId: AccountId, now: Instant): DeletedAccount? {
        val household = lockOwnHousehold(accountId)?.householdId
        val ended = household != null && settle(household, accountId, now)
        // Ses connexions du temps réel se ferment : sa session n'existe plus.
        publishLive(LiveSignal.Access(accountId))
        return if (deleteAccount(accountId)) DeletedAccount(household.takeIf { ended }) else null
    }

    /** Règle le foyer selon le domaine. Vrai s'il est supprimé en entier. */
    private fun JdbcTransaction.settle(id: HouseholdId, accountId: AccountId, now: Instant): Boolean =
        when (val closure = checkNotNull(loadHousehold(id).closeAccount(accountId))) {
            AccountClosure.HouseholdStays -> {
                leaveHousehold(id, accountId, now)
                false
            }
            is AccountClosure.HouseholdEnds -> {
                endHousehold(id, closure.caregivers, now)
                true
            }
        }

    private fun JdbcTransaction.leaveHousehold(id: HouseholdId, accountId: AccountId, now: Instant) {
        revokeInvitationsBy(id, accountId, now)
        deleteMembership(id, accountId)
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
