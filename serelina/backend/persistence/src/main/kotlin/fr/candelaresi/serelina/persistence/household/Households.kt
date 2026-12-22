package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.day.NightHours
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.domain.household.HouseholdUsage
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.schema.EventsTable
import fr.candelaresi.serelina.persistence.schema.FreezerBagsTable
import fr.candelaresi.serelina.persistence.schema.GrowthMeasurementsTable
import fr.candelaresi.serelina.persistence.schema.HouseholdsTable
import fr.candelaresi.serelina.persistence.schema.MedicationsTable
import fr.candelaresi.serelina.persistence.schema.MembershipsTable
import fr.candelaresi.serelina.persistence.schema.PersonsTable
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.time.LocalTime

// Le dépôt du foyer lui-même : la table `households` (B-102, B-105, B-110 ; base-de-donnees.md).
// Toutes ces fonctions tournent dans une transaction qui a déclaré le foyer (règle par ligne, V003).

data class HouseholdRow(
    val id: HouseholdId,
    val timezone: HouseholdTimezone,
    val nightStart: LocalTime,
    val nightEnd: LocalTime,
    /** Le congélateur est activé pour tout le foyer (B-110). */
    val freezerEnabled: Boolean,
)

/** Le foyer déclaré par la transaction (`Database.inHousehold`). */
fun JdbcTransaction.findHousehold(householdId: HouseholdId): HouseholdRow? =
    HouseholdsTable.selectAll().where { HouseholdsTable.id eq householdId }.singleOrNull()?.let {
        HouseholdRow(
            id = it[HouseholdsTable.id],
            timezone = HouseholdTimezone.trusted(it[HouseholdsTable.timezone]),
            nightStart = it[HouseholdsTable.nightStart],
            nightEnd = it[HouseholdsTable.nightEnd],
            freezerEnabled = it[HouseholdsTable.freezerEnabled],
        )
    }

/**
 * Verrouille la ligne du foyer jusqu'à la fin de la transaction (`FOR UPDATE`) : deux changements de
 * membres du même foyer passent l'un après l'autre, et la règle « au moins un parent » voit toujours
 * l'état à jour. Vrai si le foyer existe.
 */
fun JdbcTransaction.lockHousehold(householdId: HouseholdId): Boolean =
    !HouseholdsTable.select(HouseholdsTable.id)
        .where { HouseholdsTable.id eq householdId }
        .forUpdate(ForUpdateOption.ForUpdate)
        .empty()

/**
 * Verrou partagé sur la ligne du foyer (`FOR SHARE`) : plusieurs lectures et créations d'invitation
 * passent ensemble, mais attendent un changement de membres en cours ([lockHousehold]), et le
 * bloquent jusqu'à leur fin. Un parent passé aidant ne peut donc plus créer d'invitation « au même
 * moment ». Vrai si le foyer existe.
 */
fun JdbcTransaction.shareLockHousehold(householdId: HouseholdId): Boolean =
    !HouseholdsTable.select(HouseholdsTable.id)
        .where { HouseholdsTable.id eq householdId }
        .forUpdate(ForUpdateOption.PostgreSQL.ForShare)
        .empty()

/**
 * Le foyer d'un nouveau parent : le foyer, sa fiche adulte (pour ses propres contractions, médicaments,
 * températures) et son adhésion de parent. Sert à la confirmation de l'adresse (B-103, B-104) et au
 * membre retiré d'un foyer, qui retrouve un foyer vide (décision de Thomas du 2026-12-20, B-105).
 *
 * Déclare le nouveau foyer pour le reste de la transaction : la règle par ligne n'accepte que des
 * lignes du foyer déclaré (migration V003). L'identifiant est tiré ici, jamais reçu d'un client.
 * Les heures de nuit prennent la valeur par défaut de la base.
 */
fun JdbcTransaction.createHouseholdForParent(
    accountId: AccountId,
    displayName: String,
    timezone: HouseholdTimezone,
    now: Instant,
    adultPerson: PersonId = PersonId.random(),
): HouseholdId {
    val household = HouseholdId.random()
    declare(Database.HOUSEHOLD_SETTING, household.value.toString())
    HouseholdsTable.insert {
        it[id] = household
        it[HouseholdsTable.timezone] = timezone.value
        it[createdAt] = now
        it[updatedAt] = now
    }
    insertMembership(household, accountId, Role.PARENT, displayName, now, adultPerson)
    return household
}

/** Active ou coupe le congélateur du foyer. Vrai si l'interrupteur a changé. */
fun JdbcTransaction.setFreezerEnabled(householdId: HouseholdId, enabled: Boolean, now: Instant): Boolean =
    HouseholdsTable.update({ (HouseholdsTable.id eq householdId) and (HouseholdsTable.freezerEnabled neq enabled) }) {
        it[freezerEnabled] = enabled
        it[updatedAt] = now
    } > 0

/** Les réglages du foyer (B-113) : le fuseau et la plage de nuit. */
fun JdbcTransaction.updateHouseholdSettings(householdId: HouseholdId, timezone: HouseholdTimezone, night: NightHours, now: Instant) {
    HouseholdsTable.update({ HouseholdsTable.id eq householdId }) {
        it[HouseholdsTable.timezone] = timezone.value
        it[nightStart] = night.start
        it[nightEnd] = night.end
        it[updatedAt] = now
    }
}

/**
 * Ce que contient le foyer déclaré, pour savoir s'il est vide (`HouseholdUsage`) : tout sauf l'adhésion
 * et la fiche adulte de [accountId]. Les invitations en attente ne comptent pas (`HouseholdUsage`).
 */
fun JdbcTransaction.householdUsage(householdId: HouseholdId, accountId: AccountId): HouseholdUsage {
    val ownPerson = MembershipsTable.select(MembershipsTable.personId)
        .where { (MembershipsTable.householdId eq householdId) and (MembershipsTable.accountId eq accountId) }
        .singleOrNull()?.get(MembershipsTable.personId)
    val otherPersons = PersonsTable.selectAll().where {
        (PersonsTable.householdId eq householdId) and (if (ownPerson == null) Op.TRUE else PersonsTable.id neq ownPerson)
    }.count()
    val otherMembers = MembershipsTable.selectAll()
        .where { (MembershipsTable.householdId eq householdId) and (MembershipsTable.accountId neq accountId) }
        .count()
    val records = EventsTable.selectAll().where { EventsTable.householdId eq householdId }.count() +
        MedicationsTable.selectAll().where { MedicationsTable.householdId eq householdId }.count() +
        GrowthMeasurementsTable.selectAll().where { GrowthMeasurementsTable.householdId eq householdId }.count() +
        FreezerBagsTable.selectAll().where { FreezerBagsTable.householdId eq householdId }.count()
    return HouseholdUsage(
        otherMembers = otherMembers.toInt(),
        otherPersons = otherPersons.toInt(),
        records = records.toInt(),
    )
}

/** Supprime le foyer déclaré et tout ce qu'il contient (clés étrangères `ON DELETE CASCADE`). */
fun JdbcTransaction.deleteHousehold(householdId: HouseholdId) {
    HouseholdsTable.deleteWhere { id eq householdId }
}
