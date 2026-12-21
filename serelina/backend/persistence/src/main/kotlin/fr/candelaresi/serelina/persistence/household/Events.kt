package fr.candelaresi.serelina.persistence.household

import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventDetails
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.event.MedicationDetails
import fr.candelaresi.serelina.domain.person.PersonKind
import fr.candelaresi.serelina.persistence.schema.EventsTable
import fr.candelaresi.serelina.persistence.schema.MedicationsTable
import fr.candelaresi.serelina.persistence.schema.PersonsTable
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant

// Le dépôt des saisies (B-107 ; base-de-donnees.md, table `events`), dans le foyer déclaré (et toujours
// filtré sur lui, en plus de la règle par ligne). Les règles (heures, `details`, minuteurs) sont dans le
// domaine (`Event`, `Timer`) ; ici, seulement la lecture et l'écriture.

/** Une saisie telle qu'elle est en base, avec ses dates d'écriture. */
data class EventRow(val event: Event, val createdAt: Instant, val updatedAt: Instant) {
    override fun toString(): String = "EventRow(event=$event)"
}

/**
 * La sorte de la personne [personId] du foyer déclaré, en verrouillant sa ligne jusqu'à la fin de la
 * transaction : deux minuteurs démarrés en même temps pour la même personne passent l'un après l'autre, et
 * le second voit le premier (deux au plus). `FOR NO KEY UPDATE` : n'empêche pas les autres saisies de
 * pointer vers cette personne (clé étrangère). `null` si elle n'existe pas.
 */
fun JdbcTransaction.lockPersonForEvents(householdId: HouseholdId, personId: PersonId): PersonKind? =
    PersonsTable.select(PersonsTable.kind)
        .where { (PersonsTable.householdId eq householdId) and (PersonsTable.id eq personId) }
        .forUpdate(ForUpdateOption.PostgreSQL.ForNoKeyUpdate)
        .singleOrNull()
        ?.let { PersonKind.trusted(it[PersonsTable.kind]) }

/**
 * La personne de la saisie [eventId], sans verrou : pour verrouiller d'abord la personne, puis la saisie,
 * toujours dans cet ordre (comme une création), et ne jamais s'attendre en croix.
 */
fun JdbcTransaction.findEventPerson(householdId: HouseholdId, eventId: EventId): PersonId? =
    EventsTable.select(EventsTable.personId)
        .where { (EventsTable.householdId eq householdId) and (EventsTable.id eq eventId) }
        .singleOrNull()
        ?.get(EventsTable.personId)

/** La saisie [eventId], verrouillée jusqu'à la fin de la transaction (deux téléphones sur le même minuteur). */
fun JdbcTransaction.lockEvent(householdId: HouseholdId, eventId: EventId): EventRow? =
    EventsTable.selectAll()
        .where { (EventsTable.householdId eq householdId) and (EventsTable.id eq eventId) }
        .forUpdate()
        .singleOrNull()
        ?.toEventRow()

/** Les minuteurs en cours de la personne (deux au plus), du plus ancien au plus récent. */
fun JdbcTransaction.runningTimers(householdId: HouseholdId, personId: PersonId): List<Event> =
    EventsTable.selectAll()
        .where { (EventsTable.householdId eq householdId) and (EventsTable.personId eq personId) and EventsTable.endedAt.isNull() }
        .orderBy(EventsTable.startedAt to SortOrder.ASC)
        .map { it.toEventRow().event }

/** Enregistre une nouvelle saisie. `false` si l'identifiant est déjà pris dans ce foyer (renvoi du client). */
fun JdbcTransaction.insertEvent(householdId: HouseholdId, event: Event, now: Instant): Boolean =
    EventsTable.insertIgnore {
        it[EventsTable.householdId] = householdId
        it[id] = event.id
        it[createdAt] = now
        writeEvent(it, event, now)
    }.insertedCount == 1

fun JdbcTransaction.updateEvent(householdId: HouseholdId, event: Event, now: Instant) {
    EventsTable.update({ (EventsTable.householdId eq householdId) and (EventsTable.id eq event.id) }) { writeEvent(it, event, now) }
}

fun JdbcTransaction.deleteEvent(householdId: HouseholdId, eventId: EventId) {
    EventsTable.deleteWhere { (EventsTable.householdId eq householdId) and (EventsTable.id eq eventId) }
}

/**
 * La dose de la fiche [medicationId] de la personne [personId] (pour la copier dans une prise), ou `null`
 * si cette personne n'a pas cette fiche. Une fiche archivée compte : une prise peut être notée après coup.
 */
fun JdbcTransaction.medicationDose(householdId: HouseholdId, personId: PersonId, medicationId: MedicationId): MedicationDetails? =
    MedicationsTable.select(MedicationsTable.doseAmount, MedicationsTable.doseUnit)
        .where {
            (MedicationsTable.householdId eq householdId) and (MedicationsTable.personId eq personId) and (MedicationsTable.id eq medicationId)
        }
        .singleOrNull()
        ?.let { MedicationDetails(it[MedicationsTable.doseAmount], it[MedicationsTable.doseUnit]) }

private fun writeEvent(it: UpdateBuilder<*>, event: Event, now: Instant) {
    it[EventsTable.personId] = event.personId
    it[EventsTable.type] = event.type.code
    it[EventsTable.startedAt] = event.startedAt
    it[EventsTable.endedAt] = event.endedAt
    it[EventsTable.medicationId] = event.medicationId
    it[EventsTable.details] = event.details.toJson()
    it[EventsTable.enteredBy] = event.enteredBy
    it[EventsTable.updatedAt] = now
}

internal fun ResultRow.toEventRow(): EventRow {
    val type = EventType.trusted(this[EventsTable.type])
    return EventRow(
        event = Event(
            id = this[EventsTable.id],
            personId = this[EventsTable.personId],
            type = type,
            startedAt = this[EventsTable.startedAt],
            endedAt = this[EventsTable.endedAt],
            medicationId = this[EventsTable.medicationId],
            details = EventDetails.trusted(type, this[EventsTable.details]),
            enteredBy = this[EventsTable.enteredBy],
        ),
        createdAt = this[EventsTable.createdAt],
        updatedAt = this[EventsTable.updatedAt],
    )
}
