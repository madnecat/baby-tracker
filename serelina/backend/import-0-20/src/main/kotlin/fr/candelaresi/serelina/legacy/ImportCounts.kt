package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.persistence.schema.EventsTable
import fr.candelaresi.serelina.persistence.schema.FreezerBagsTable
import fr.candelaresi.serelina.persistence.schema.GrowthMeasurementsTable
import fr.candelaresi.serelina.persistence.schema.MedicationsTable
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Ce qu'un foyer contient : compté dans la 0.20 puis, une fois écrit, dans la v1.0. Les deux doivent être égaux. */
data class ImportCounts(val eventsByType: Map<String, Int>, val growth: Int, val bags: Int) {
    val events: Int get() = eventsByType.values.sum()
}

internal fun LegacyHousehold.counts() =
    ImportCounts(events.groupingBy { it.type }.eachCount(), growth.size, bags.size)

/** Relu dans la base, dans la même transaction que l'écriture. */
internal fun JdbcTransaction.importedCounts(household: HouseholdId): ImportCounts {
    val number = EventsTable.id.count()
    return ImportCounts(
        eventsByType = EventsTable.select(EventsTable.type, number)
            .where { EventsTable.householdId eq household }
            .groupBy(EventsTable.type)
            .associate { it[EventsTable.type] to it[number].toInt() },
        growth = GrowthMeasurementsTable.selectAll().where { GrowthMeasurementsTable.householdId eq household }.count().toInt(),
        bags = FreezerBagsTable.selectAll().where { FreezerBagsTable.householdId eq household }.count().toInt(),
    )
}

internal fun JdbcTransaction.importedMedications(household: HouseholdId): Int =
    MedicationsTable.selectAll().where { MedicationsTable.householdId eq household }.count().toInt()
