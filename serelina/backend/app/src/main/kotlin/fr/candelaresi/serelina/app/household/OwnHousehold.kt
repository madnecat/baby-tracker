package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.household.MembershipRow
import fr.candelaresi.serelina.persistence.household.findMembership
import fr.candelaresi.serelina.persistence.household.lockHousehold
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/**
 * L'adhésion du compte, son foyer verrouillé et déclaré, ou `null` s'il n'en a pas (B-113 : changer son prénom,
 * supprimer son compte). Relue sous le verrou : si le compte vient de changer de foyer, on recommence avec le nouveau.
 * Dans `Database.central`, et avant d'écrire dans `accounts` : toujours le foyer d'abord, puis le compte.
 */
internal tailrec fun JdbcTransaction.lockOwnHousehold(accountId: AccountId): MembershipRow? {
    val seen = findMembership(accountId)?.householdId ?: return null
    declare(Database.HOUSEHOLD_SETTING, seen.value.toString())
    lockHousehold(seen)
    val current = findMembership(accountId)
    return if (current?.householdId == seen) current else lockOwnHousehold(accountId)
}
