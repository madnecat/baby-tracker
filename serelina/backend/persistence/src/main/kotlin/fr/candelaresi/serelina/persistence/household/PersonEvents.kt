package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.persistence.schema.EventsTable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.min
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Duration
import java.time.Instant

// La lecture des saisies d'une personne pour Aujourd'hui, les Tendances et le Journal (B-112), en DSL Exposed,
// filtrée sur le foyer en plus de la règle par ligne (index `events_person_time_idx`, `events_person_type_time_idx`,
// `events_running_idx`). L'écriture reste dans `Events.kt`.

/**
 * Jusqu'où remonter avant [from] pour trouver une saisie commencée plus tôt qui touche encore la période (une nuit
 * commencée la veille, un sommeil oublié puis arrêté le lendemain). Au-delà, la saisie est ignorée.
 */
val EVENT_LOOKBACK: Duration = Duration.ofDays(2)

/**
 * Les saisies de la personne qui touchent `[from, to)`, de la plus ancienne à la plus récente : commencées dans la
 * période, ou un peu avant ([EVENT_LOOKBACK]) et finies après [from], et tout minuteur encore en cours commencé avant [to].
 */
fun JdbcTransaction.personEvents(householdId: HouseholdId, personId: PersonId, from: Instant, to: Instant): List<EventRow> =
    EventsTable.selectAll()
        .where {
            (EventsTable.householdId eq householdId) and (EventsTable.personId eq personId) and (EventsTable.startedAt less to) and
                ((EventsTable.startedAt greaterEq from.minus(EVENT_LOOKBACK)) or EventsTable.endedAt.isNull())
        }
        .orderBy(EventsTable.startedAt to SortOrder.ASC, EventsTable.id to SortOrder.ASC)
        .map { it.toEventRow() }
        .filter { it.event.startedAt >= from || (it.event.endedAt ?: to) > from }

/** La saisie la plus récente de chaque type de [types] (pour « Dernières fois », même ancienne). */
fun JdbcTransaction.latestEvents(householdId: HouseholdId, personId: PersonId, types: Collection<EventType>): Map<EventType, EventRow> =
    types.mapNotNull { type ->
        EventsTable.selectAll()
            .where { (EventsTable.householdId eq householdId) and (EventsTable.personId eq personId) and (EventsTable.type eq type.code) }
            .orderBy(EventsTable.startedAt to SortOrder.DESC, EventsTable.id to SortOrder.DESC)
            .limit(1)
            .singleOrNull()
            ?.let { type to it.toEventRow() }
    }.toMap()

/** Le début de la toute première saisie de la personne (`null` : rien de noté ; premier jour d'Aujourd'hui, moyennes). */
fun JdbcTransaction.firstEventStart(householdId: HouseholdId, personId: PersonId): Instant? {
    val first = EventsTable.startedAt.min()
    return EventsTable.select(first)
        .where { (EventsTable.householdId eq householdId) and (EventsTable.personId eq personId) }
        .singleOrNull()
        ?.get(first)
}
