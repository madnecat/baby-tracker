package fr.candelaresi.serelina.domain.event

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.PersonId
import kotlinx.serialization.json.JsonObject
import java.time.Duration
import java.time.Instant

/** Une saisie telle que le client l'envoie (`PUT …/events/{eventId}`), avant vérification. */
data class EventDraft(
    val id: EventId,
    val personId: PersonId,
    val type: EventType,
    val startedAt: Instant,
    val endedAt: Instant?,
    val medicationId: MedicationId?,
    val details: JsonObject,
)

/** Ce qu'un `PATCH` change : seulement les champs non nuls. Dans [details], un champ à `null` est retiré. */
data class EventChanges(val startedAt: Instant?, val endedAt: Instant?, val details: JsonObject?)

/**
 * Une saisie (B-107 ; api.md « Saisies et minuteurs »). Les saisies simples n'ont pas d'autre objet métier
 * (décision DDD léger du 2026-12-15) : leurs règles sont ici et dans [EventDetails]. Un minuteur en cours
 * ([isRunning]) passe par [Timer].
 *
 * Règles : fin après le début, rien à plus de [MAX_AHEAD] dans le futur (horloge d'un téléphone en avance),
 * `details` valide pour le type, une prise de médicament vise une fiche (et elle seule).
 * Une saisie instantanée (biberon, couche, médicament, température) a sa fin égale à son début.
 */
data class Event(
    val id: EventId,
    val personId: PersonId,
    val type: EventType,
    val startedAt: Instant,
    val endedAt: Instant?,
    val medicationId: MedicationId?,
    val details: EventDetails,
    /** Le compte qui a fait la saisie ; vide si ce compte a été supprimé (« ancien membre »). */
    val enteredBy: AccountId?,
) {
    val isRunning: Boolean get() = endedAt == null

    override fun toString(): String = "Event(id=$id, type=$type)"

    /** Le même identifiant renvoyé pour la même personne et le même type : un renvoi, pas un conflit (`PUT` idempotent). */
    fun isSameEntryAs(draft: EventDraft): Boolean = personId == draft.personId && type == draft.type

    /**
     * Un aidant change une saisie d'un enfant (api.md, « Rôles ») s'il l'a faite, ou si c'est un minuteur en
     * cours (l'arrêter, le corriger), ou arrêté depuis moins de [CAREGIVER_AFTER_STOP] : le temps de dire la
     * qualité d'une tétée qu'il vient d'arrêter (H2.6). Pas une tétée finie depuis longtemps par un parent.
     */
    fun caregiverMayChange(account: AccountId, now: Instant): Boolean =
        enteredBy == account || (type.isTimer && (isRunning || checkNotNull(endedAt) >= now.minus(CAREGIVER_AFTER_STOP)))

    /** Un aidant ne supprime que ses propres saisies. */
    fun caregiverMayDelete(account: AccountId): Boolean = enteredBy == account

    /**
     * `PATCH` : corrige les heures (H2.11) ou des champs de `details` (qualité H2.6, intensité H8.3). Une
     * fin donnée à un minuteur en cours l'arrête, comme l'action `stop`.
     */
    fun correct(changes: EventChanges, now: Instant): EventOutcome<Event> = checked {
        var event = this
        changes.details?.let { patch ->
            EventDetails.checkClientKeys(type, patch)
            event = event.copy(details = event.details.patched(type, patch, isRunning))
        }
        if (changes.startedAt != null || changes.endedAt != null) event = event.retimed(changes.startedAt, changes.endedAt, now)
        event.also { it.checkSidesFit() }
    }

    /** Les côtés d'une tétée terminée ne dépassent pas sa durée, pauses ôtées (api.md « Saisies »). */
    private fun checkSidesFit() {
        val feed = details as? BreastfeedingDetails ?: return
        val end = endedAt ?: return
        val sides = feed.sides ?: return
        val paused = feed.pauses.sumOf { Duration.between(it.from, it.to ?: end).seconds }
        if (sides.totalSeconds > Duration.between(startedAt, end).seconds - paused) {
            invalid("details.sides", "Sides add up to more than the feed")
        }
    }

    private fun retimed(newStart: Instant?, newEnd: Instant?, now: Instant): Event {
        val start = newStart ?: startedAt
        checkRealistic("startedAt", start, now)
        if (!type.isTimer) {
            if (newEnd != null && newEnd != start) refuse(EventProblem.TIMES_INVALID, "endedAt", "This entry has no duration")
            return copy(startedAt = start, endedAt = start)
        }
        val moved = copy(startedAt = start, details = (details as? BreastfeedingDetails)?.movedStart(startedAt, start) ?: details)
        if (isRunning) {
            if (newEnd == null) {
                if (start > now) refuse(EventProblem.TIMES_INVALID, "startedAt", "A running timer cannot start in the future")
                return moved
            }
            return Timer.stopped(moved, newEnd, now, field = "endedAt")
        }
        val end = newEnd ?: checkNotNull(endedAt)
        checkTimes(start, end, now)
        return moved.copy(endedAt = end, details = (moved.details as? BreastfeedingDetails)?.fittedTo(start, end) ?: moved.details)
    }

    companion object {
        /** Une horloge de téléphone un peu en avance passe ; une saisie « demain » non. */
        val MAX_AHEAD: Duration = Duration.ofMinutes(5)

        /**
         * Le plus tôt qu'une saisie peut porter : bien avant toute donnée réelle (Serelina et la 0.20 sont
         * récentes), mais assez tard pour que les calculs de dates ne débordent jamais. Une horloge de téléphone
         * déréglée, ou un client forgé, pouvait sinon enregistrer un minuteur commencé en l'an -5000 : son début
         * entrait dans l'estimation du sommeil, où `Instant.toEpochMilli` déborde, et Aujourd'hui, les Tendances,
         * le Journal et l'export tombaient en `500` pour cette personne tant que la saisie restait (P-15).
         */
        val MIN_TIME: Instant = Instant.parse("2000-01-01T00:00:00Z")

        /** Après l'arrêt d'un minuteur, l'aidant peut encore le compléter (qualité, « Après ») pendant ce temps. */
        val CAREGIVER_AFTER_STOP: Duration = Duration.ofMinutes(15)

        /**
         * `PUT` : la saisie, vérifiée. [medicationDose] est la dose de la fiche visée (prise de médicament) :
         * copiée dans la saisie, champ par champ, sauf si la feuille l'a changée.
         */
        fun create(draft: EventDraft, enteredBy: AccountId, now: Instant, medicationDose: MedicationDetails?): EventOutcome<Event> = checked {
            val type = draft.type
            EventDetails.checkClientKeys(type, draft.details)
            if ((type == EventType.MEDICATION) != (draft.medicationId != null)) {
                invalid("medicationId", if (draft.medicationId == null) "A medication entry needs medicationId" else "Only a medication entry has medicationId")
            }
            checkRealistic("startedAt", draft.startedAt, now)
            val endedAt = when {
                !type.isTimer -> draft.endedAt?.takeIf { it != draft.startedAt }?.let {
                    refuse(EventProblem.TIMES_INVALID, "endedAt", "This entry has no duration")
                } ?: draft.startedAt
                draft.endedAt == null -> {
                    if (draft.startedAt > now) refuse(EventProblem.TIMES_INVALID, "startedAt", "A running timer cannot start in the future")
                    null
                }
                else -> draft.endedAt.also { checkTimes(draft.startedAt, it, now) }
            }
            var details = EventDetails.read(type, draft.details)
            if (details is MedicationDetails && medicationDose != null) {
                details = MedicationDetails(details.doseAmount ?: medicationDose.doseAmount, details.doseUnit ?: medicationDose.doseUnit)
            }
            if (details is BreastfeedingDetails) details = details.created(draft.startedAt, endedAt)
            Event(draft.id, draft.personId, type, draft.startedAt, endedAt, draft.medicationId, details, enteredBy)
        }

        /**
         * Une saisie terminée reprise de la 0.20 (B-117, `migration-0.20.md`) : heures et `details` vérifiés comme
         * pour une saisie de l'app. L'import garantit lui-même la fiche visée par une prise et la fin d'une saisie
         * sans durée. L'auteur peut manquer (un parent qui n'a pas de compte v1.0). À supprimer avec l'import.
         */
        fun imported(draft: EventDraft, enteredBy: AccountId?, now: Instant): EventOutcome<Event> = checked {
            val endedAt = draft.endedAt ?: refuse(EventProblem.TIMES_INVALID, "endedAt", "An imported entry is finished")
            checkRealistic("startedAt", draft.startedAt, now)
            checkTimes(draft.startedAt, endedAt, now)
            val details = EventDetails.read(draft.type, draft.details)
            Event(draft.id, draft.personId, draft.type, draft.startedAt, endedAt, draft.medicationId, details, enteredBy).also { it.checkSidesFit() }
        }

        /** Un instant plausible : ni trop dans le futur ([MAX_AHEAD]), ni avant [MIN_TIME] (débordement des calculs de dates). */
        internal fun checkRealistic(field: String, at: Instant, now: Instant) {
            if (at > now.plus(MAX_AHEAD)) refuse(EventProblem.TIMES_INVALID, field, "At most 5 minutes in the future")
            if (at < MIN_TIME) refuse(EventProblem.TIMES_INVALID, field, "Before the year 2000")
        }

        internal fun checkTimes(start: Instant, end: Instant, now: Instant) {
            if (end < start) refuse(EventProblem.TIMES_INVALID, "endedAt", "End must be after start")
            checkRealistic("endedAt", end, now)
        }
    }
}

/** Les champs envoyés par un `PATCH` remplacent les anciens ; l'état d'un minuteur en cours ne se change pas ainsi. */
private fun EventDetails.patched(type: EventType, patch: JsonObject, running: Boolean): EventDetails {
    val merged = EventDetails.read(type, EventDetails.merge(toJson(), patch))
    if (this !is BreastfeedingDetails || merged !is BreastfeedingDetails || !running) return merged
    if ("sides" in patch) invalid("details.sides", "The sides of a running feed come from the timer")
    // « Un appui sur Droite corrige » (H2.3) : tant que rien n'est compté, le côté en cours suit le premier côté.
    val nothingCounted = sides == SideTimes.ZERO && pauses.isEmpty() && currentSide == firstSide
    return if (nothingCounted && merged.firstSide != null) merged.copy(currentSide = merged.firstSide) else merged
}

/** Une tétée qui commence : un minuteur part du premier côté ; une tétée notée après coup ne dépasse pas sa durée. */
private fun BreastfeedingDetails.created(start: Instant, end: Instant?): BreastfeedingDetails {
    if (end == null) {
        if (firstSide == null) invalid("details.firstSide", "A running feed needs its first side")
        if (sides != null) invalid("details.sides", "The sides of a running feed come from the timer")
        return copy(sides = SideTimes.ZERO, currentSide = firstSide, sideSince = start)
    }
    if (sides != null && sides.totalSeconds > Duration.between(start, end).seconds) {
        invalid("details.sides", "Sides add up to more than the feed")
    }
    return this
}
