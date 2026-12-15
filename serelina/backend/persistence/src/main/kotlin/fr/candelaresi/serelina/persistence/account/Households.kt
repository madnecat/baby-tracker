package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

// Ce que la connexion lit et crée côté foyer : l'adhésion du compte, son foyer, les personnes visibles,
// et le foyer créé à la confirmation de l'adresse (api.md, `POST /auth/verify-email`).

data class MembershipRow(val householdId: HouseholdId, val role: String, val personId: PersonId?)

data class HouseholdRow(val id: HouseholdId, val timezone: HouseholdTimezone)

data class PersonRow(
    val id: PersonId,
    val kind: String,
    val displayName: String,
    val sex: String?,
    val birthDate: LocalDate?,
    val dueDate: LocalDate?,
) {
    override fun toString(): String = "PersonRow(id=$id, kind=$kind)"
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
                it.getString("role"),
                it.getObject("person_id", UUID::class.java)?.let(::PersonId),
            )
        }
}

/** Le foyer déclaré par la transaction (`Database.inHousehold`). */
fun JdbcTransaction.findHousehold(householdId: HouseholdId): HouseholdRow? =
    queryOne("SELECT id, timezone FROM households WHERE id = ?", householdId.value) {
        HouseholdRow(HouseholdId(it.getObject("id", UUID::class.java)), HouseholdTimezone.trusted(it.getString("timezone")))
    }

/** Les personnes du foyer déclaré, enfants d'abord, puis par date de création. [childrenOnly] : la vue d'un aidant. */
fun JdbcTransaction.listPersons(childrenOnly: Boolean): List<PersonRow> =
    queryList(
        """SELECT id, kind, display_name, sex, birth_date, due_date FROM persons
           WHERE (? = false OR kind = 'child')
           ORDER BY kind DESC, created_at, id""",
        childrenOnly,
    ) {
        PersonRow(
            id = PersonId(it.getObject("id", UUID::class.java)),
            kind = it.getString("kind"),
            displayName = it.getString("display_name"),
            sex = it.getString("sex"),
            birthDate = it.getObject("birth_date", LocalDate::class.java),
            dueDate = it.getObject("due_date", LocalDate::class.java),
        )
    }

/**
 * Le foyer d'un nouveau parent : le foyer, sa fiche adulte (pour ses propres contractions, médicaments,
 * températures) et son adhésion de parent. B-105 (foyers, membres, invitations) s'en sert aussi.
 *
 * Déclare le nouveau foyer pour le reste de la transaction : la règle par ligne n'accepte que des
 * lignes du foyer déclaré (migration V003). L'identifiant est tiré ici, jamais reçu d'un client.
 */
fun JdbcTransaction.createHouseholdForParent(accountId: AccountId, displayName: String, timezone: HouseholdTimezone, now: Instant): HouseholdId {
    val household = HouseholdId.random()
    val householdId = household.value
    val personId = UUID.randomUUID()
    declare(Database.HOUSEHOLD_SETTING, householdId.toString())
    update("INSERT INTO households (id, timezone, created_at, updated_at) VALUES (?, ?, ?, ?)", householdId, timezone.value, now, now)
    update(
        "INSERT INTO persons (household_id, id, kind, display_name, created_at, updated_at) VALUES (?, ?, 'adult', ?, ?, ?)",
        householdId, personId, displayName, now, now,
    )
    update(
        "INSERT INTO memberships (household_id, account_id, role, person_id, joined_at) VALUES (?, ?, 'parent', ?, ?)",
        householdId, accountId.value, personId, now,
    )
    return household
}
