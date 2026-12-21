package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.contraction.Contraction
import fr.candelaresi.serelina.domain.event.ContractionDetails
import fr.candelaresi.serelina.domain.event.EventDetails
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.persistence.schema.EventsTable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select

// Les contractions d'une personne (B-111 ; base-de-donnees.md, table `events`, type `contraction`), en DSL
// Exposed, filtrées sur le foyer déclaré en plus de la règle par ligne. Elles s'écrivent par les saisies
// (`Events.kt`) ; ici, seulement la lecture pour les séries (index `events_person_type_time_idx`).

/** Toutes les contractions de la personne [personId], de la plus ancienne à la plus récente. */
fun JdbcTransaction.contractions(householdId: HouseholdId, personId: PersonId): List<Contraction> =
    EventsTable.select(EventsTable.id, EventsTable.startedAt, EventsTable.endedAt, EventsTable.details)
        .where {
            (EventsTable.householdId eq householdId) and (EventsTable.personId eq personId) and
                (EventsTable.type eq EventType.CONTRACTION.code)
        }
        .orderBy(EventsTable.startedAt to SortOrder.ASC, EventsTable.id to SortOrder.ASC)
        .map {
            val details = EventDetails.trusted(EventType.CONTRACTION, it[EventsTable.details]) as? ContractionDetails
                ?: error("Contraction ${it[EventsTable.id]} has unexpected details")
            Contraction(it[EventsTable.id], it[EventsTable.startedAt], it[EventsTable.endedAt], details.intensity)
        }
