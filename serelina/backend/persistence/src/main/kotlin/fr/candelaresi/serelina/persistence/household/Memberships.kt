package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.household.Household
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.schema.AccountsTable
import fr.candelaresi.serelina.persistence.schema.EventsTable
import fr.candelaresi.serelina.persistence.schema.MembershipsTable
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant

// Le dépôt des adhésions : la table `memberships` (B-105 ; base-de-donnees.md). Un compte n'a qu'un
// foyer en v1.0 (index unique sur `account_id`). Écrire exige le foyer déclaré (règle `ecriture`, V003).

data class MembershipRow(val householdId: HouseholdId, val role: Role, val personId: PersonId?)

/** Un membre tel que l'écran Foyer le montre (H5.1, H5.5). */
data class MemberRow(
    val accountId: AccountId,
    val displayName: String,
    val role: Role,
    val joinedAt: Instant,
    /** Les saisies faites par ce compte dans ce foyer (« 126 saisies », H5.5). */
    val entryCount: Int,
) {
    override fun toString(): String = "MemberRow(accountId=$accountId, role=$role)"
}

/**
 * L'adhésion du compte (un seul foyer par compte en v1.0). Déclare le compte pour le reste de la
 * transaction : la règle par ligne ne montre que l'adhésion du compte déclaré (migration V003).
 */
fun JdbcTransaction.findMembership(accountId: AccountId): MembershipRow? {
    declare(Database.ACCOUNT_SETTING, accountId.value.toString())
    return MembershipsTable.select(MembershipsTable.householdId, MembershipsTable.role, MembershipsTable.personId)
        .where { MembershipsTable.accountId eq accountId }
        .singleOrNull()
        ?.let { MembershipRow(it[MembershipsTable.householdId], it[MembershipsTable.role], it[MembershipsTable.personId]) }
}

/** Le foyer déclaré et ses membres, pour l'objet métier `Household`. */
fun JdbcTransaction.loadHousehold(householdId: HouseholdId): Household =
    Household(
        id = householdId,
        members = MembershipsTable.select(MembershipsTable.accountId, MembershipsTable.role)
            .where { MembershipsTable.householdId eq householdId }
            .map { Household.Member(it[MembershipsTable.accountId], it[MembershipsTable.role]) },
    )

/** Le nombre de saisies de chaque compte dans le foyer déclaré (« 126 saisies », H5.5). */
private fun JdbcTransaction.entriesByAccount(householdId: HouseholdId): Map<AccountId, Int> {
    val entries = EventsTable.enteredBy.count()
    return EventsTable.select(EventsTable.enteredBy, entries)
        .where { (EventsTable.householdId eq householdId) and EventsTable.enteredBy.isNotNull() }
        .groupBy(EventsTable.enteredBy)
        .associate { checkNotNull(it[EventsTable.enteredBy]) to it[entries].toInt() }
}

/**
 * Les membres du foyer déclaré, parents d'abord puis par date d'arrivée, avec leur prénom (table
 * `accounts`, du niveau central) et leur nombre de saisies.
 */
fun JdbcTransaction.listMembers(householdId: HouseholdId): List<MemberRow> {
    val entries = entriesByAccount(householdId)
    return MembershipsTable.join(AccountsTable, JoinType.INNER, onColumn = MembershipsTable.accountId, otherColumn = AccountsTable.id)
        .select(MembershipsTable.accountId, AccountsTable.displayName, MembershipsTable.role, MembershipsTable.joinedAt)
        .where { MembershipsTable.householdId eq householdId }
        // 'parent' > 'caregiver' : l'ordre décroissant des rôles met les parents d'abord.
        .orderBy(
            MembershipsTable.role to SortOrder.DESC,
            MembershipsTable.joinedAt to SortOrder.ASC,
            MembershipsTable.accountId to SortOrder.ASC,
        )
        .map {
            val account = it[MembershipsTable.accountId]
            MemberRow(
                accountId = account,
                displayName = it[AccountsTable.displayName],
                role = it[MembershipsTable.role],
                joinedAt = it[MembershipsTable.joinedAt],
                entryCount = entries[account] ?: 0,
            )
        }
}

/**
 * Fait entrer [accountId] dans le foyer déclaré avec [role]. Un parent reçoit sa fiche adulte
 * (prénom du compte), d'identifiant [adultPerson] ; un aidant n'en a pas.
 */
fun JdbcTransaction.insertMembership(
    householdId: HouseholdId,
    accountId: AccountId,
    role: Role,
    displayName: String,
    now: Instant,
    adultPerson: PersonId = PersonId.random(),
) {
    val person = if (role.hasAdultProfile) insertAdultPerson(householdId, accountId, displayName, now, adultPerson) else null
    MembershipsTable.insert {
        it[MembershipsTable.householdId] = householdId
        it[MembershipsTable.accountId] = accountId
        it[MembershipsTable.role] = role
        it[personId] = person
        it[joinedAt] = now
    }
}

/**
 * Le nouveau rôle d'un membre. Un parent qui devient aidant perd le lien vers sa fiche adulte (un aidant
 * n'en a pas, contrainte CHECK), mais la fiche et ses saisies restent dans le foyer. Un aidant qui devient
 * parent reçoit une nouvelle fiche adulte.
 */
fun JdbcTransaction.updateMemberRole(householdId: HouseholdId, accountId: AccountId, role: Role, displayName: String, now: Instant) {
    val person = if (role.hasAdultProfile) insertAdultPerson(householdId, accountId, displayName, now) else null
    MembershipsTable.update({ (MembershipsTable.householdId eq householdId) and (MembershipsTable.accountId eq accountId) }) {
        it[MembershipsTable.role] = role
        it[personId] = person
    }
}

/** Retire [accountId] du foyer déclaré. Ses saisies et sa fiche adulte restent (« Ses saisies restent », H5.6). */
fun JdbcTransaction.deleteMembership(householdId: HouseholdId, accountId: AccountId) {
    MembershipsTable.deleteWhere { (MembershipsTable.householdId eq householdId) and (MembershipsTable.accountId eq accountId) }
}
