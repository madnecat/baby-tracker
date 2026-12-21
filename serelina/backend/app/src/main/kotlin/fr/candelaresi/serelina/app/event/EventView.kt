package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.medication.medicationView
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.persistence.household.EventRow
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant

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

/**
 * La saisie [row] dans le format de l'API ; une prise de médicament répond aussi l'état de sa fiche après
 * elle, calculé à [now] (B-108 ; api.md « Médicaments »).
 */
internal fun JdbcTransaction.responseOf(row: EventRow, householdId: HouseholdId, now: Instant): EventResponse {
    val response = row.toResponse()
    val medicationId = row.event.medicationId ?: return response
    return response.copy(medication = medicationView(householdId, medicationId, now))
}
