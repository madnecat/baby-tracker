package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.event.Side
import fr.candelaresi.serelina.domain.event.TimerAction
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

// Lire ce que le client envoie aux routes des saisies (B-107), comme `RequestParsing.kt` des personnes.
// L'identifiant de la saisie dans l'adresse : `404` s'il est mal formé. Dans le corps : `400 VALIDATION_FAILED`
// avec son champ. Le contenu de `details` est lu par le domaine (`EventDetails`).

internal fun eventIdOf(raw: String?): EventId = raw?.let(::parseUuid)?.let(::EventId) ?: throw notFound()

internal fun bodyPersonIdOf(raw: String): PersonId = parseUuid(raw)?.let(::PersonId) ?: invalid("personId", "Must be a person id")

internal fun bodyMedicationIdOf(raw: String?): MedicationId? =
    raw?.let { parseUuid(it)?.let(::MedicationId) ?: invalid("medicationId", "Must be a medication id") }

internal fun eventTypeOf(raw: String): EventType =
    EventType.parse(raw) ?: invalid("type", "Must be one of ${EventType.entries.joinToString { it.code }}")

internal fun timerActionOf(raw: String): TimerAction =
    TimerAction.entries.firstOrNull { it.code == raw } ?: invalid("action", "Must be pause, resume, switchSide or stop")

internal fun sideOf(raw: String?): Side? =
    raw?.let { code -> Side.entries.firstOrNull { it.code == code } ?: invalid("side", "Must be left or right") }

/** Un instant ISO 8601 (`2026-12-20T14:02:00Z`, ou avec un décalage), ou `null` si absent. */
internal fun instantOf(field: String, raw: String?): Instant? = raw?.let {
    try {
        OffsetDateTime.parse(it).toInstant()
    } catch (_: DateTimeParseException) {
        invalid(field, "Must be an ISO-8601 date and time with its offset")
    }
}
