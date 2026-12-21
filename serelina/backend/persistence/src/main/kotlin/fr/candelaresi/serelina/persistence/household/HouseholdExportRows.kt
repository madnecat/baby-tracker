package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.persistence.schema.EventsTable
import fr.candelaresi.serelina.persistence.schema.GrowthMeasurementsTable
import fr.candelaresi.serelina.persistence.schema.MedicationsTable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.selectAll

// Les lectures de l'export (B-113, H6.8) : tout le foyer déclaré, toutes personnes confondues, y compris ce que
// les écrans cachent (fonctions coupées, fiches de médicaments retirées). Filtrées sur le foyer en plus de la
// règle par ligne. Les poches viennent de `freezerBags`, les personnes et membres de `listPersons`, `listMembers`.

/**
 * Toutes les saisies du foyer, de la plus ancienne à la plus récente, **au fil de l'eau** : PostgreSQL les donne
 * par paquets ([FETCH_SIZE]), jamais toutes en mémoire. À parcourir une seule fois, dans la transaction.
 */
fun JdbcTransaction.allEvents(householdId: HouseholdId): Sequence<EventRow> =
    EventsTable.selectAll()
        .where { EventsTable.householdId eq householdId }
        .orderBy(EventsTable.startedAt to SortOrder.ASC, EventsTable.id to SortOrder.ASC)
        .fetchSize(FETCH_SIZE)
        .asSequence()
        .map { it.toEventRow() }

private const val FETCH_SIZE = 500

/** Toutes les fiches de médicaments du foyer, retirées comprises (leurs prises restent dans l'historique). */
fun JdbcTransaction.allMedications(householdId: HouseholdId): List<MedicationRow> =
    MedicationsTable.selectAll()
        .where { MedicationsTable.householdId eq householdId }
        .orderBy(MedicationsTable.createdAt to SortOrder.ASC, MedicationsTable.id to SortOrder.ASC)
        .map { it.toMedicationRow() }

/** Toutes les mesures de croissance du foyer, par jour de mesure. */
fun JdbcTransaction.allGrowthMeasurements(householdId: HouseholdId): List<GrowthMeasurementRow> =
    GrowthMeasurementsTable.selectAll()
        .where { GrowthMeasurementsTable.householdId eq householdId }
        .orderBy(
            GrowthMeasurementsTable.measuredOn to SortOrder.ASC,
            GrowthMeasurementsTable.createdAt to SortOrder.ASC,
            GrowthMeasurementsTable.id to SortOrder.ASC,
        )
        .map { it.toGrowthMeasurementRow() }
