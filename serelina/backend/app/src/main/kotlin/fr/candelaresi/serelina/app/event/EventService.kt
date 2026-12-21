package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.forbiddenRole
import fr.candelaresi.serelina.app.live.eventChanged
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventChanges
import fr.candelaresi.serelina.domain.event.EventDraft
import fr.candelaresi.serelina.domain.event.Timer
import fr.candelaresi.serelina.persistence.household.EventRow
import fr.candelaresi.serelina.persistence.household.MembershipRow
import fr.candelaresi.serelina.persistence.household.deleteEvent
import fr.candelaresi.serelina.persistence.household.enabledFeaturesOf
import fr.candelaresi.serelina.persistence.household.insertEvent
import fr.candelaresi.serelina.persistence.household.lockEvent
import fr.candelaresi.serelina.persistence.household.medicationDose
import fr.candelaresi.serelina.persistence.household.runningTimers
import fr.candelaresi.serelina.app.medication.medicationView
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.MedicationId
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant
import java.util.UUID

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
            lockEvent(household, draft.id)?.let { return@inMemberHousehold replayed(it, draft, member, accountId, now) }
            if (draft.type.feature !in enabledFeaturesOf(household, draft.personId)) throw featureDisabled()
            val dose = draft.medicationId?.let {
                medicationDose(household, draft.personId, it) ?: invalid("medicationId", "No such medication for this person")
            }
            val event = Event.create(draft, accountId, now, dose).orThrow()
            if (event.isRunning) Timer.checkCanStart(event.type, runningTimers(household, event.personId)).orThrow()
            // Un renvoi simultané du même identifiant (pour une autre personne) a pu l'écrire juste avant.
            if (!insertEvent(household, event, now)) return@inMemberHousehold replayed(checkNotNull(lockEvent(household, draft.id)), draft, member, accountId, now)
            eventChanged(household, event, kind)
            SavedEvent(withMedicationState(EventRow(event, now, now).toResponse(), household, now), created = true)
        }
    }

    /** Un aidant ne relit par un renvoi que ses propres saisies : sinon, le même refus qu'un autre identifiant. */
    private fun JdbcTransaction.replayed(existing: EventRow, draft: EventDraft, member: MembershipRow, accountId: AccountId, now: Instant): SavedEvent {
        if (!existing.event.isSameEntryAs(draft)) throw eventIdConflict()
        if (member.role.seesChildrenOnly && existing.event.enteredBy != accountId) throw eventIdConflict()
        return SavedEvent(withMedicationState(existing.toResponse(), member.householdId, now), created = false)
    }

    /** Une prise de médicament répond aussi l'état de sa fiche après elle (api.md « Médicaments »). */
    private fun JdbcTransaction.withMedicationState(response: EventResponse, household: HouseholdId, now: Instant): EventResponse {
        val medicationId = response.medicationId ?: return response
        return response.copy(medication = medicationView(household, MedicationId(UUID.fromString(medicationId)), now))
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
            withMedicationState(changeEntry(member, accountId, eventId, now) { it.correct(changes, now) }, member.householdId, now)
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
            eventChanged(member.householdId, event, entry.personKind)
        }
    }
}
