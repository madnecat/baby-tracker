package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventDraft
import fr.candelaresi.serelina.domain.event.EventOutcome
import fr.candelaresi.serelina.domain.event.EventProblem
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.event.OutingDetails
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant

/** Une saisie convertie, avec ses dates d'écriture dans la 0.20. */
class ConvertedEvent(val event: Event, val createdAt: Instant, val updatedAt: Instant)

/**
 * L'onglet « Maman » de la 0.20 : ses contractions, les températures marquées `mom`, et les prises de médicament sauf
 * celles marquées `baby` (une prise sans `who` date d'avant les médicaments du bébé : elle est à Maman).
 */
internal fun LegacyEvent.isForMom(details: LegacyDetails): Boolean = when (type) {
    "contraction" -> true
    "temperature" -> details.text("who") == "mom"
    "medication" -> details.text("who") != "baby"
    else -> false
}

/** Une saisie lue mais pas encore rattachée à une personne : les médicaments ont besoin de toutes les prises d'abord. */
internal class ReadEvent(val row: LegacyEvent, val type: EventType, val details: LegacyDetails) {
    val forMom: Boolean = row.isForMom(details)
    val startedAt: Instant = legacyInstant(row.startedAt, "started_at")

    /** Une saisie sans durée a sa fin à son début (règle de la v1.0) ; un minuteur en cours arrête l'import. */
    val endedAt: Instant = when {
        !type.isTimer -> startedAt
        row.endedAt == null -> reject("minuteur en cours (pas de fin) : l'arrêter ou le corriger dans la 0.20")
        else -> legacyInstant(row.endedAt, "ended_at")
    }

    companion object {
        fun of(row: LegacyEvent): ReadEvent = ReadEvent(row, EventType.parse(row.type) ?: reject("type inconnu"), LegacyDetails(row.details))
    }
}

/** La saisie v1.0, vérifiée par le domaine comme une saisie faite dans l'app ([Event.imported]). */
internal fun ReadEvent.convert(person: PersonId, medication: MedicationDose?, enteredBy: AccountId?, now: Instant): ConvertedEvent {
    val draft = EventDraft(EventId.random(), person, type, startedAt, endedAt, medication?.id, convertedDetails(medication))
    return when (val outcome = Event.imported(draft, endedAt, enteredBy, now)) {
        is EventOutcome.Accepted -> ConvertedEvent(outcome.value, legacyInstant(row.createdAt, "created_at"), legacyInstant(row.updatedAt, "updated_at"))
        is EventOutcome.Refused -> reject(
            when (outcome.refusal.problem) {
                EventProblem.TIMES_INVALID -> "heures refusées : fin avant le début, ou dans le futur"
                else -> "refusée par la v1.0 : ${outcome.refusal.field} (${outcome.refusal.message})"
            },
        )
    }
}

private fun ReadEvent.convertedDetails(medication: MedicationDose?): JsonObject = when (type) {
    EventType.BREASTFEEDING -> feedDetails(details, startedAt, endedAt)
    EventType.BOTTLE -> buildJsonObject {
        details.number("volumeMl")?.let { put("volumeMl", it.rounded()) }
        putText("contents", details.text("contents"))
    }
    EventType.DIAPER -> buildJsonObject {
        val dirty = details.flag("dirty")
        put("wet", details.flag("wet"))
        put("dirty", dirty)
        // La 0.20 garde une consistance choisie avant de décocher « selles » : elle n'a plus de sens.
        if (dirty) putText("consistency", details.text("consistency"))
    }
    EventType.OUTING -> buildJsonObject {
        putText("location", cleanLine(details.text("location"))?.cutTo(OutingDetails.LOCATION_MAX))
    }
    EventType.TEMPERATURE -> buildJsonObject {
        details.number("valueC")?.let { put("tenthsC", it.multiply(BigDecimal.TEN).rounded()) }
    }
    EventType.MEDICATION -> buildJsonObject {
        medication?.amount?.let { put("doseAmount", it) }
        putText("doseUnit", medication?.unit)
    }
    EventType.CONTRACTION -> buildJsonObject { putText("intensity", details.text("intensity")) }
    EventType.SLEEP, EventType.TUMMY_TIME -> JsonObject(emptyMap())
}

private fun JsonObjectBuilder.putText(key: String, value: String?) {
    value?.let { put(key, it) }
}

private fun String.cutTo(max: Int): String = if (codePoints(this) <= max) this else substring(0, offsetByCodePoints(0, max)).trim()

/** Une dose de la 0.20 : zéro voulait dire « pas de dose » ; trois décimales au plus en v1.0. */
internal fun LegacyDetails.dose(): BigDecimal? =
    number("doseAmount")?.setScale(3, RoundingMode.HALF_UP)?.takeIf { it.signum() != 0 }?.stripTrailingZeros()
