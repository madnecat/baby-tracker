package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.GrowthMeasurementId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.growth.GrowthMeasurement
import fr.candelaresi.serelina.persistence.schema.GrowthMeasurementsTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant

// Les mesures de croissance (B-109 ; base-de-donnees.md « Croissance »), en DSL Exposed. Chaque requête
// filtre aussi le foyer et la personne, en plus de la règle par ligne de la base.

/** Une mesure telle qu'elle est en base : l'objet métier, et qui l'a saisie (`null` : compte supprimé). */
data class GrowthMeasurementRow(val measurement: GrowthMeasurement, val enteredBy: AccountId?) {
    override fun toString(): String = "GrowthMeasurementRow(id=${measurement.id})"
}

fun JdbcTransaction.insertGrowthMeasurement(householdId: HouseholdId, measurement: GrowthMeasurement, enteredBy: AccountId, now: Instant) {
    GrowthMeasurementsTable.insert {
        it[GrowthMeasurementsTable.householdId] = householdId
        it[id] = measurement.id
        it[personId] = measurement.personId
        it[GrowthMeasurementsTable.enteredBy] = enteredBy
        it[createdAt] = now
        writeMeasurement(it, measurement, now)
    }
}

/** Les mesures de l'enfant, de la plus ancienne à la plus récente (même jour : dans l'ordre de saisie). */
fun JdbcTransaction.growthMeasurements(householdId: HouseholdId, personId: PersonId): List<GrowthMeasurementRow> =
    GrowthMeasurementsTable.selectAll()
        .where { (GrowthMeasurementsTable.householdId eq householdId) and (GrowthMeasurementsTable.personId eq personId) }
        .orderBy(
            GrowthMeasurementsTable.measuredOn to SortOrder.ASC,
            GrowthMeasurementsTable.createdAt to SortOrder.ASC,
            GrowthMeasurementsTable.id to SortOrder.ASC,
        )
        .map { it.toGrowthMeasurementRow() }

/** La mesure [measurementId] de l'enfant [personId], verrouillée jusqu'à la fin de la transaction (deux corrections en même temps). */
fun JdbcTransaction.lockGrowthMeasurement(householdId: HouseholdId, personId: PersonId, measurementId: GrowthMeasurementId): GrowthMeasurementRow? =
    GrowthMeasurementsTable.selectAll()
        .where {
            (GrowthMeasurementsTable.householdId eq householdId) and (GrowthMeasurementsTable.personId eq personId) and
                (GrowthMeasurementsTable.id eq measurementId)
        }
        .forUpdate()
        .singleOrNull()
        ?.toGrowthMeasurementRow()

fun JdbcTransaction.updateGrowthMeasurement(householdId: HouseholdId, measurement: GrowthMeasurement, now: Instant) {
    GrowthMeasurementsTable.update({ (GrowthMeasurementsTable.householdId eq householdId) and (GrowthMeasurementsTable.id eq measurement.id) }) {
        writeMeasurement(it, measurement, now)
    }
}

/** Supprime la mesure (définitivement : une mesure fausse n'a pas d'historique à garder). `false` : elle n'existait pas. */
fun JdbcTransaction.deleteGrowthMeasurement(householdId: HouseholdId, personId: PersonId, measurementId: GrowthMeasurementId): Boolean =
    GrowthMeasurementsTable.deleteWhere {
        (GrowthMeasurementsTable.householdId eq householdId) and (GrowthMeasurementsTable.personId eq personId) and
            (GrowthMeasurementsTable.id eq measurementId)
    } > 0

private fun writeMeasurement(it: UpdateBuilder<*>, measurement: GrowthMeasurement, now: Instant) {
    it[GrowthMeasurementsTable.measuredOn] = measurement.measuredOn
    it[GrowthMeasurementsTable.weightG] = measurement.weightG
    it[GrowthMeasurementsTable.lengthMm] = measurement.lengthMm
    it[GrowthMeasurementsTable.headCircumferenceMm] = measurement.headCircumferenceMm
    it[GrowthMeasurementsTable.notes] = measurement.notes
    it[GrowthMeasurementsTable.updatedAt] = now
}

internal fun ResultRow.toGrowthMeasurementRow() = GrowthMeasurementRow(
    measurement = GrowthMeasurement(
        id = this[GrowthMeasurementsTable.id],
        personId = this[GrowthMeasurementsTable.personId],
        measuredOn = this[GrowthMeasurementsTable.measuredOn],
        weightG = this[GrowthMeasurementsTable.weightG],
        lengthMm = this[GrowthMeasurementsTable.lengthMm],
        headCircumferenceMm = this[GrowthMeasurementsTable.headCircumferenceMm],
        notes = this[GrowthMeasurementsTable.notes],
    ),
    enteredBy = this[GrowthMeasurementsTable.enteredBy],
)
