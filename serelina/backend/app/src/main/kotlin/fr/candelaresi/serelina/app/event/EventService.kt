package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.forbiddenRole
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventChanges
import fr.candelaresi.serelina.domain.event.EventDraft
import fr.candelaresi.serelina.domain.event.Timer
import fr.candelaresi.serelina.persistence.household.EventRow
import fr.candelaresi.serelina.persistence.household.deleteEvent
import fr.candelaresi.serelina.persistence.household.enabledFeaturesOf
import fr.candelaresi.serelina.persistence.household.insertEvent
import fr.candelaresi.serelina.persistence.household.lockEvent
import fr.candelaresi.serelina.persistence.household.medicationDose
import fr.candelaresi.serelina.persistence.household.runningTimers
import fr.candelaresi.serelina.persistence.household.updateEvent
import java.time.Clock
import java.time.Instant

/** Une saisie enregistrée, et si elle vient d'être créée (`201`) ou existait déjà (renvoi : `200`). */
class SavedEvent(val event: EventResponse, val created: Boolean)

/**
 * Noter, corriger, supprimer une saisie (B-107 ; api.md « Saisies et minuteurs »). Parents et aidants (pour
 * les enfants). Les règles sont dans les objets métier `Event` et `Timer` ; ici, la transaction, les verrous,
 * les droits de l'aidant, l'enregistrement et l'avis du temps réel. Les actions de minuteur : [TimerService].
 */
class EventService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    /**
     * `PUT /households/{h}/events/{eventId}` : crée la saisie. Un identifiant déjà pris dans le foyer, pour la
     * même personne et le même type, répond la saisie telle qu'elle est, sans rien changer (renvoi après une
     * coupure, double appui) ; pour une autre personne ou un autre type, `EVENT_ID_CONFLICT`.
     */
    fun put(accountId: AccountId, rawHouseholdId: String?, rawEventId: String?, request: PutEventRequest): SavedEvent {
        val draft = EventDraft(
            id = eventIdOf(rawEventId),
            personId = bodyPersonIdOf(request.personId),
            type = eventTypeOf(request.type),
            startedAt = instantOf("startedAt", request.startedAt) ?: invalid("startedAt", "Start is required"),
            endedAt = instantOf("endedAt", request.endedAt),
            medicationId = medicationIdOf(request.medicationId),
            details = request.details,
        )
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { member ->
            val household = member.householdId
            val kind = lockPersonFor(member, draft.personId)
            lockEvent(household, draft.id)?.let { return@inMemberHousehold replayed(it, draft) }
            if (draft.type.feature !in enabledFeaturesOf(household, draft.personId)) throw featureDisabled()
            val dose = draft.medicationId?.let {
                medicationDose(household, draft.personId, it) ?: invalid("medicationId", "No such medication for this person")
            }
            val event = Event.create(draft, accountId, now, dose).orThrow()
            if (event.isRunning) Timer.checkCanStart(event.type, runningTimers(household, event.personId)).orThrow()
            // Un renvoi simultané du même identifiant (pour une autre personne) a pu l'écrire juste avant.
            if (!insertEvent(household, event, now)) return@inMemberHousehold replayed(checkNotNull(lockEvent(household, draft.id)), draft)
            eventChanged(household, event.personId, event.id, kind)
            SavedEvent(EventRow(event, now, now).toResponse(), created = true)
        }
    }

    private fun replayed(existing: EventRow, draft: EventDraft): SavedEvent {
        if (!existing.event.isSameEntryAs(draft)) throw eventIdConflict()
        return SavedEvent(existing.toResponse(), created = false)
    }

    /** `PATCH /households/{h}/events/{eventId}` : heures (H2.11), qualité (H2.6), intensité (H8.3)… */
    fun patch(accountId: AccountId, rawHouseholdId: String?, rawEventId: String?, request: PatchEventRequest): EventResponse {
        val eventId = eventIdOf(rawEventId)
        val changes = EventChanges(
            startedAt = instantOf("startedAt", request.startedAt),
            endedAt = instantOf("endedAt", request.endedAt),
            details = request.details,
        )
        val now = Instant.now(clock)
        return access.inMemberHousehold(accountId, rawHouseholdId) { member ->
            val entry = lockEntry(member, eventId)
            entry.checkMayChange(member, accountId)
            val before = entry.row.event
            val after = before.correct(changes, now).orThrow()
            if (after == before) return@inMemberHousehold entry.row.toResponse()
            updateEvent(member.householdId, after, now)
            eventChanged(member.householdId, after.personId, after.id, entry.personKind)
            entry.row.copy(event = after, updatedAt = now).toResponse()
        }
    }

    /** `DELETE /households/{h}/events/{eventId}`. Un aidant ne supprime que ses propres saisies (`403` sinon). */
    fun delete(accountId: AccountId, rawHouseholdId: String?, rawEventId: String?) {
        val eventId = eventIdOf(rawEventId)
        access.inMemberHousehold(accountId, rawHouseholdId) { member ->
            val entry = lockEntry(member, eventId)
            val event = entry.row.event
            if (member.role.seesChildrenOnly && !event.caregiverMayDelete(accountId)) throw forbiddenRole()
            deleteEvent(member.householdId, eventId)
            eventChanged(member.householdId, event.personId, event.id, entry.personKind)
        }
    }
}
