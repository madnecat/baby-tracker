package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.unauthenticated
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.household.MembershipRow
import fr.candelaresi.serelina.persistence.household.findMembership
import fr.candelaresi.serelina.persistence.household.lockHousehold
import fr.candelaresi.serelina.persistence.household.shareLockHousehold
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/**
 * Qui a le droit d'entrer dans `/households/{householdId}/…` (docs/v1/api.md, « Rôles et accès ») :
 * l'identifiant de l'adresse sert seulement à **choisir** le foyer ; le serveur vérifie toujours dans
 * `memberships` que le compte en est membre, avant de déclarer ce foyer à la base.
 *
 * Pas membre (ou identifiant mal formé) : `404`, pour ne pas confirmer qu'il existe. Un aidant sur une
 * route de parent : `403 FORBIDDEN_ROLE`. Les deux refus sont loggés `authz.denied` (logs.md).
 */
class HouseholdAccess(private val database: Database) {
    /** L'adhésion du compte à ce foyer, quel que soit son rôle (routes P+A). */
    fun member(accountId: AccountId, rawHouseholdId: String?): MembershipRow {
        val requested = householdIdOf(rawHouseholdId)
        val membership = database.asAccount(accountId) { findMembership(accountId) }
        if (requested == null || membership == null || membership.householdId != requested) {
            denied(requested)
            throw notFound()
        }
        return membership
    }

    /** L'adhésion actuelle du compte, sans contrôle (le temps réel revérifie ainsi une connexion ouverte, B-107). */
    fun currentMembership(accountId: AccountId): MembershipRow? = database.asAccount(accountId) { findMembership(accountId) }

    /** L'adhésion d'un **parent** de ce foyer (routes P). */
    fun parent(accountId: AccountId, rawHouseholdId: String?): MembershipRow {
        val membership = member(accountId, rawHouseholdId)
        if (!membership.role.managesHousehold) {
            denied(membership.householdId)
            throw forbiddenRole()
        }
        return membership
    }

    /**
     * Une transaction dans le foyer d'un **parent** (routes P qui lisent ou écrivent). L'adhésion est
     * vérifiée avant de déclarer le foyer ([parent]), puis **revérifiée dans la transaction**, sous un verrou partagé du foyer : un parent
     * retiré ou passé aidant entre-temps ne peut plus rien lire ni écrire.
     */
    fun <T> inParentHousehold(accountId: AccountId, rawHouseholdId: String?, block: JdbcTransaction.(HouseholdId) -> T): T =
        inCheckedHousehold(accountId, parent(accountId, rawHouseholdId).householdId, parentsOnly = true) { block(it.householdId) }

    /**
     * Comme [inParentHousehold], mais la ligne du foyer est verrouillée **en exclusif** (`FOR UPDATE`) au lieu du
     * verrou partagé : pour une route qui modifie la ligne `households` elle-même (l'interrupteur du congélateur,
     * B-110). Deux transactions qui tiennent le verrou partagé et veulent toutes deux modifier la ligne
     * s'attendraient l'une l'autre (interblocage) ; ici la seconde attend simplement la fin de la première.
     */
    fun <T> inParentHouseholdLocked(accountId: AccountId, rawHouseholdId: String?, block: JdbcTransaction.(HouseholdId) -> T): T =
        inCheckedHousehold(accountId, parent(accountId, rawHouseholdId).householdId, parentsOnly = true, exclusive = true) { block(it.householdId) }

    /**
     * Une transaction dans le foyer d'un **membre**, parent ou aidant (routes P+A, B-107). Mêmes vérifications
     * que [inParentHousehold] ; le bloc reçoit l'adhésion revérifiée, pour appliquer les règles de l'aidant
     * (seulement les enfants, seulement ses propres saisies à supprimer).
     */
    fun <T> inMemberHousehold(accountId: AccountId, rawHouseholdId: String?, block: JdbcTransaction.(MembershipRow) -> T): T =
        inCheckedHousehold(accountId, member(accountId, rawHouseholdId).householdId, parentsOnly = false, block = block)

    private fun <T> inCheckedHousehold(
        accountId: AccountId,
        id: HouseholdId,
        parentsOnly: Boolean,
        exclusive: Boolean = false,
        block: JdbcTransaction.(MembershipRow) -> T,
    ): T = database.inHousehold(id) {
        // Verrou partagé d'abord : un changement de rôle ou un retrait en cours finit avant la
        // revérification, et aucun ne peut commencer avant la fin de ce bloc.
        val locked = if (exclusive) lockHousehold(id) else shareLockHousehold(id)
        if (!locked) {
            denied(id)
            throw notFound()
        }
        val again = findMembership(accountId)
        if (again == null || again.householdId != id) {
            denied(id)
            throw notFound()
        }
        if (parentsOnly && !again.role.managesHousehold) {
            denied(id)
            throw forbiddenRole()
        }
        // Un blocage (B-114) prend le même verrou : une requête commencée juste avant lui n'écrit plus rien après.
        if (findAccount(accountId)?.isBlocked != false) throw unauthenticated()
        block(again)
    }

    /** `authz.denied` (WARN), avec le foyer demandé s'il est connu. */
    fun denied(householdId: HouseholdId?) {
        AppLog.warn(LogEvent.AUTHZ_DENIED, LogField.HOUSEHOLD_ID to householdId?.value)
    }
}
