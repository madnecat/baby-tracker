package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.domain.household.HouseholdUsage
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.queryOne
import fr.candelaresi.serelina.persistence.update
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import java.time.LocalTime
import java.util.UUID

// Le dépôt du foyer lui-même : la table `households` (B-102, B-105 ; base-de-donnees.md).
// Toutes ces fonctions tournent dans une transaction qui a déclaré le foyer (règle par ligne, V003).

data class HouseholdRow(
    val id: HouseholdId,
    val timezone: HouseholdTimezone,
    val nightStart: LocalTime,
    val nightEnd: LocalTime,
)

/** Le foyer déclaré par la transaction (`Database.inHousehold`). */
fun JdbcTransaction.findHousehold(householdId: HouseholdId): HouseholdRow? =
    queryOne("SELECT id, timezone, night_start, night_end FROM households WHERE id = ?", householdId.value) {
        HouseholdRow(
            id = HouseholdId(it.getObject("id", UUID::class.java)),
            timezone = HouseholdTimezone.trusted(it.getString("timezone")),
            nightStart = it.getObject("night_start", LocalTime::class.java),
            nightEnd = it.getObject("night_end", LocalTime::class.java),
        )
    }

/**
 * Verrouille la ligne du foyer jusqu'à la fin de la transaction (`FOR UPDATE`) : deux changements de
 * membres du même foyer passent l'un après l'autre, et la règle « au moins un parent » voit toujours
 * l'état à jour. Vrai si le foyer existe.
 */
fun JdbcTransaction.lockHousehold(householdId: HouseholdId): Boolean =
    queryOne("SELECT 1 FROM households WHERE id = ? FOR UPDATE", householdId.value) { true } ?: false

/**
 * Le foyer d'un nouveau parent : le foyer, sa fiche adulte (pour ses propres contractions, médicaments,
 * températures) et son adhésion de parent. Sert à la confirmation de l'adresse (B-103, B-104) et au
 * membre retiré d'un foyer, qui retrouve un foyer vide (décision de Thomas du 2026-12-20, B-105).
 *
 * Déclare le nouveau foyer pour le reste de la transaction : la règle par ligne n'accepte que des
 * lignes du foyer déclaré (migration V003). L'identifiant est tiré ici, jamais reçu d'un client.
 */
fun JdbcTransaction.createHouseholdForParent(accountId: AccountId, displayName: String, timezone: HouseholdTimezone, now: Instant): HouseholdId {
    val household = HouseholdId.random()
    declare(Database.HOUSEHOLD_SETTING, household.value.toString())
    update("INSERT INTO households (id, timezone, created_at, updated_at) VALUES (?, ?, ?, ?)", household.value, timezone.value, now, now)
    insertMembership(household, accountId, Role.PARENT, displayName, now)
    return household
}

/**
 * Ce que contient le foyer déclaré, pour savoir s'il est vide (`HouseholdUsage`) : tout sauf l'adhésion
 * et la fiche adulte de [accountId], invitations encore en attente comprises.
 */
fun JdbcTransaction.householdUsage(householdId: HouseholdId, accountId: AccountId, now: Instant): HouseholdUsage =
    checkNotNull(
        queryOne(
            """SELECT
                 (SELECT count(*) FROM memberships WHERE household_id = ? AND account_id <> ?) AS other_members,
                 (SELECT count(*) FROM persons p WHERE p.household_id = ? AND p.id IS DISTINCT FROM
                     (SELECT person_id FROM memberships WHERE household_id = ? AND account_id = ?)) AS other_persons,
                 (SELECT count(*) FROM events WHERE household_id = ?)
                   + (SELECT count(*) FROM medications WHERE household_id = ?)
                   + (SELECT count(*) FROM growth_measurements WHERE household_id = ?)
                   + (SELECT count(*) FROM freezer_bags WHERE household_id = ?) AS records,
                 (SELECT count(*) FROM invitations WHERE household_id = ? AND used_at IS NULL AND revoked_at IS NULL
                     AND expires_at > ?) AS pending_invitations""",
            householdId.value, accountId.value,
            householdId.value, householdId.value, accountId.value,
            householdId.value, householdId.value, householdId.value, householdId.value,
            householdId.value, now,
        ) {
            HouseholdUsage(
                otherMembers = it.getInt("other_members"),
                otherPersons = it.getInt("other_persons"),
                records = it.getInt("records"),
                pendingInvitations = it.getInt("pending_invitations"),
            )
        },
    )

/** Supprime le foyer déclaré et tout ce qu'il contient (clés étrangères `ON DELETE CASCADE`). */
fun JdbcTransaction.deleteHousehold(householdId: HouseholdId) {
    update("DELETE FROM households WHERE id = ?", householdId.value)
}
