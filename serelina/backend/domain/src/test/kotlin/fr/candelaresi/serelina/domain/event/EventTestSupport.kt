package fr.candelaresi.serelina.domain.event

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.time.Instant
import kotlin.test.fail

// Outils des tests des saisies (B-107). L'heure est fixe : le 20 décembre 2026 à 14:00 UTC.

internal val NOW: Instant = Instant.parse("2026-12-20T14:00:00Z")
internal val PERSON = PersonId.random()
internal val ACCOUNT = AccountId.random()

internal fun at(time: String): Instant = Instant.parse("2026-12-20T${time}Z")

internal fun json(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

internal fun draft(
    type: EventType,
    start: String = "13:00:00",
    end: String? = null,
    details: String = "{}",
    medicationId: MedicationId? = null,
) = EventDraft(EventId.random(), PERSON, type, at(start), end?.let(::at), medicationId, json(details))

internal fun <T> EventOutcome<T>.ok(): T = when (this) {
    is EventOutcome.Accepted -> value
    is EventOutcome.Refused -> fail("refusé : $refusal")
}

internal fun EventOutcome<*>.refusal(): EventRefusal = when (this) {
    is EventOutcome.Accepted -> fail("accepté : $value")
    is EventOutcome.Refused -> refusal
}

internal fun create(draft: EventDraft, dose: MedicationDetails? = null): EventOutcome<Event> = Event.create(draft, ACCOUNT, NOW, dose)

internal val Event.feed: BreastfeedingDetails get() = details as BreastfeedingDetails
