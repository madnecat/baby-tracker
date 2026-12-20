package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.persistence.household.EventRow

/** Une saisie dans le format de l'API (B-107). */
internal fun EventRow.toResponse(): EventResponse = EventResponse(
    id = event.id.toString(),
    personId = event.personId.toString(),
    type = event.type.code,
    startedAt = event.startedAt.toString(),
    endedAt = event.endedAt?.toString(),
    medicationId = event.medicationId?.toString(),
    details = event.details.toJson(),
    enteredBy = event.enteredBy?.toString(),
    createdAt = createdAt.toString(),
    updatedAt = updatedAt.toString(),
)
