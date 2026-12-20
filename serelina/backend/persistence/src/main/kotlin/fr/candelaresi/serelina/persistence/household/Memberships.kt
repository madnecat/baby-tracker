package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.household.Household
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.instant
import fr.candelaresi.serelina.persistence.queryList
import fr.candelaresi.serelina.persistence.queryOne
import fr.candelaresi.serelina.persistence.update
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import java.util.UUID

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
    return queryOne("SELECT household_id, role, person_id FROM memberships WHERE account_id = ?", accountId.value) {
        MembershipRow(
            HouseholdId(it.getObject("household_id", UUID::class.java)),
            Role.trusted(it.getString("role")),
            it.getObject("person_id", UUID::class.java)?.let(::PersonId),
        )
    }
}

/** Le foyer déclaré et ses membres, pour l'objet métier `Household`. */
fun JdbcTransaction.loadHousehold(householdId: HouseholdId): Household =
    Household(
        id = householdId,
        members = queryList("SELECT account_id, role FROM memberships WHERE household_id = ?", householdId.value) {
            Household.Member(AccountId(it.getObject("account_id", UUID::class.java)), Role.trusted(it.getString("role")))
        },
    )

/**
 * Les membres du foyer déclaré, parents d'abord puis par date d'arrivée, avec leur prénom (table
 * `accounts`, du niveau central) et leur nombre de saisies.
 */
fun JdbcTransaction.listMembers(householdId: HouseholdId): List<MemberRow> =
    queryList(
        """SELECT m.account_id, a.display_name, m.role, m.joined_at,
                  (SELECT count(*) FROM events e WHERE e.household_id = m.household_id AND e.entered_by = m.account_id) AS entries
           FROM memberships m JOIN accounts a ON a.id = m.account_id
           WHERE m.household_id = ?
           ORDER BY m.role = 'parent' DESC, m.joined_at, m.account_id""",
        householdId.value,
    ) {
        MemberRow(
            accountId = AccountId(it.getObject("account_id", UUID::class.java)),
            displayName = it.getString("display_name"),
            role = Role.trusted(it.getString("role")),
            joinedAt = checkNotNull(it.instant("joined_at")),
            entryCount = it.getInt("entries"),
        )
    }

/**
 * Fait entrer [accountId] dans le foyer déclaré avec [role]. Un parent reçoit sa fiche adulte
 * (prénom du compte) ; un aidant n'en a pas.
 */
fun JdbcTransaction.insertMembership(householdId: HouseholdId, accountId: AccountId, role: Role, displayName: String, now: Instant) {
    val person = if (role.hasAdultProfile) insertAdultPerson(householdId, displayName, now) else null
    update(
        "INSERT INTO memberships (household_id, account_id, role, person_id, joined_at) VALUES (?, ?, ?, ?, ?)",
        householdId.value, accountId.value, role.code, person?.value, now,
    )
}

/**
 * Le nouveau rôle d'un membre. Un parent qui devient aidant perd le lien vers sa fiche adulte (un aidant
 * n'en a pas, contrainte CHECK), mais la fiche et ses saisies restent dans le foyer. Un aidant qui devient
 * parent reçoit une nouvelle fiche adulte.
 */
fun JdbcTransaction.updateMemberRole(householdId: HouseholdId, accountId: AccountId, role: Role, displayName: String, now: Instant) {
    val person = if (role.hasAdultProfile) insertAdultPerson(householdId, displayName, now) else null
    update(
        "UPDATE memberships SET role = ?, person_id = ? WHERE household_id = ? AND account_id = ?",
        role.code, person?.value, householdId.value, accountId.value,
    )
}

/** Retire [accountId] du foyer déclaré. Ses saisies et sa fiche adulte restent (« Ses saisies restent », H5.6). */
fun JdbcTransaction.deleteMembership(householdId: HouseholdId, accountId: AccountId) {
    update("DELETE FROM memberships WHERE household_id = ? AND account_id = ?", householdId.value, accountId.value)
}
