package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.persistence.schema.EventsTable
import fr.candelaresi.serelina.persistence.schema.MedicationsTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant

// Les fiches de médicaments (B-108 ; base-de-donnees.md « Médicaments »), en DSL Exposed. Chaque requête
// filtre aussi le foyer, en plus de la règle par ligne de la base.

/** Une fiche telle qu'elle est en base : l'objet métier, et s'il a été retiré. */
data class MedicationRow(val medication: Medication, val archived: Boolean) {
    override fun toString(): String = "MedicationRow(id=${medication.id})"
}

fun JdbcTransaction.insertMedication(householdId: HouseholdId, medication: Medication, now: Instant) {
    MedicationsTable.insert {
        it[MedicationsTable.householdId] = householdId
        it[id] = medication.id
        it[personId] = medication.personId
        it[presetKey] = medication.presetKey
        it[createdAt] = now
        writeMedication(it, medication, now)
    }
}

/** La fiche [medicationId], verrouillée jusqu'à la fin de la transaction (deux parents qui la modifient). */
fun JdbcTransaction.lockMedication(householdId: HouseholdId, medicationId: MedicationId): MedicationRow? =
    MedicationsTable.selectAll()
        .where { (MedicationsTable.householdId eq householdId) and (MedicationsTable.id eq medicationId) }
        .forUpdate()
        .singleOrNull()
        ?.toMedicationRow()

/** La fiche [medicationId], sans verrou, retirée ou non. */
fun JdbcTransaction.findMedication(householdId: HouseholdId, medicationId: MedicationId): MedicationRow? =
    MedicationsTable.selectAll()
        .where { (MedicationsTable.householdId eq householdId) and (MedicationsTable.id eq medicationId) }
        .singleOrNull()
        ?.toMedicationRow()

fun JdbcTransaction.updateMedication(householdId: HouseholdId, medication: Medication, now: Instant) {
    MedicationsTable.update({ (MedicationsTable.householdId eq householdId) and (MedicationsTable.id eq medication.id) }) {
        writeMedication(it, medication, now)
    }
}

/** Retire la fiche (H2.17) : elle n'est plus listée ; ses prises restent dans l'historique. */
fun JdbcTransaction.archiveMedication(householdId: HouseholdId, medicationId: MedicationId, now: Instant) {
    MedicationsTable.update({ (MedicationsTable.householdId eq householdId) and (MedicationsTable.id eq medicationId) }) {
        it[archivedAt] = now
        it[updatedAt] = now
    }
}

/** Les fiches actives de la personne, de la plus ancienne à la plus récente (l'ordre de H2.13). */
fun JdbcTransaction.activeMedications(householdId: HouseholdId, personId: PersonId): List<Medication> =
    MedicationsTable.selectAll()
        .where {
            (MedicationsTable.householdId eq householdId) and (MedicationsTable.personId eq personId) and MedicationsTable.archivedAt.isNull()
        }
        .orderBy(MedicationsTable.createdAt to SortOrder.ASC, MedicationsTable.id to SortOrder.ASC)
        .map { it.toMedicationRow().medication }

/**
 * Les heures de prise de chaque fiche de [medicationIds] : toutes celles d'après [since], et la plus récente
 * de chacune même plus ancienne (« dernière prise »), pour calculer leur état (`stateAt`).
 */
fun JdbcTransaction.doseTimes(householdId: HouseholdId, medicationIds: List<MedicationId>, since: Instant): Map<MedicationId, List<Instant>> {
    if (medicationIds.isEmpty()) return emptyMap()
    val ofThese = (EventsTable.householdId eq householdId) and (EventsTable.type eq EventType.MEDICATION.code) and
        (EventsTable.medicationId inList medicationIds)
    val recent = EventsTable.select(EventsTable.medicationId, EventsTable.startedAt)
        .where { ofThese and (EventsTable.startedAt greater since) }
        .map { checkNotNull(it[EventsTable.medicationId]) to it[EventsTable.startedAt] }
    val latest = EventsTable.startedAt.max()
    val last = EventsTable.select(EventsTable.medicationId, latest)
        .where { ofThese }
        .groupBy(EventsTable.medicationId)
        .mapNotNull { row -> row[latest]?.let { checkNotNull(row[EventsTable.medicationId]) to it } }
    return (recent + last).groupBy({ it.first }, { it.second }).mapValues { (_, times) -> times.distinct() }
}

private fun writeMedication(it: UpdateBuilder<*>, medication: Medication, now: Instant) {
    it[MedicationsTable.name] = medication.name
    it[MedicationsTable.doseAmount] = medication.doseAmount
    it[MedicationsTable.doseUnit] = medication.doseUnit
    it[MedicationsTable.intervalMinutes] = medication.intervalMinutes
    it[MedicationsTable.maxDosesPer24h] = medication.maxDosesPer24h
    it[MedicationsTable.daily] = medication.daily
    it[MedicationsTable.updatedAt] = now
}

private fun ResultRow.toMedicationRow() = MedicationRow(
    medication = Medication(
        id = this[MedicationsTable.id],
        personId = this[MedicationsTable.personId],
        name = this[MedicationsTable.name],
        presetKey = this[MedicationsTable.presetKey],
        doseAmount = this[MedicationsTable.doseAmount]?.stripTrailingZeros(),
        doseUnit = this[MedicationsTable.doseUnit],
        intervalMinutes = this[MedicationsTable.intervalMinutes],
        daily = this[MedicationsTable.daily],
        maxDosesPer24h = this[MedicationsTable.maxDosesPer24h],
    ),
    archived = this[MedicationsTable.archivedAt] != null,
)
