package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.household.MembershipRow
import fr.candelaresi.serelina.persistence.household.findMembership
import java.util.UUID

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
        val requested = rawHouseholdId?.let(::parseUuid)?.let(::HouseholdId)
        val membership = database.asAccount(accountId) { findMembership(accountId) }
        if (requested == null || membership == null || membership.householdId != requested) {
            denied(requested)
            throw notFound()
        }
        return membership
    }

    /** L'adhésion d'un **parent** de ce foyer (routes P). */
    fun parent(accountId: AccountId, rawHouseholdId: String?): MembershipRow {
        val membership = member(accountId, rawHouseholdId)
        if (membership.role != Role.PARENT) {
            denied(membership.householdId)
            throw forbiddenRole()
        }
        return membership
    }

    private fun denied(householdId: HouseholdId?) {
        AppLog.warn(LogEvent.AUTHZ_DENIED, LogField.HOUSEHOLD_ID to householdId?.value)
    }
}

/** Un UUID lu dans l'adresse, ou `null` s'il est mal formé (la route répond alors `404`). */
internal fun parseUuid(raw: String): UUID? =
    runCatching { UUID.fromString(raw) }.getOrNull()?.takeIf { it.toString() == raw.lowercase() }
