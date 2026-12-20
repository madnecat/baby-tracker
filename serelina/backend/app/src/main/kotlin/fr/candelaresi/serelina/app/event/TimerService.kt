package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.TimerActionRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.event.Timer
import fr.candelaresi.serelina.persistence.household.updateEvent
import java.time.Clock
import java.time.Instant

/**
 * Les actions sur un minuteur en cours (B-107 ; `POST /households/{h}/events/{eventId}/timer`) : pause,
 * reprise, changement de côté, arrêt. Le serveur en déduit les pauses et le temps de chaque côté (objet métier
 * `Timer`) : deux téléphones qui agissent sur le même minuteur passent l'un après l'autre (verrou de la saisie)
 * et ne s'écrasent pas. Un aidant peut arrêter ou corriger le minuteur d'un enfant.
 */
class TimerService(
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    fun act(accountId: AccountId, rawHouseholdId: String?, rawEventId: String?, request: TimerActionRequest): EventResponse {
        val eventId = eventIdOf(rawEventId)
        val action = timerActionOf(request.action)
        val now = Instant.now(clock)
        val at = instantOf("at", request.at) ?: now
        return access.inMemberHousehold(accountId, rawHouseholdId) { member ->
            val entry = lockEntry(member, eventId)
            entry.checkMayChange(member, accountId)
            val before = entry.row.event
            val after = Timer.act(before, action, at, now).orThrow()
            // Une pause déjà faite par l'autre téléphone ne change rien : pas d'écriture, pas d'avis.
            if (after == before) return@inMemberHousehold entry.row.toResponse()
            updateEvent(member.householdId, after, now)
            eventChanged(member.householdId, after.personId, after.id, entry.personKind)
            entry.row.copy(event = after, updatedAt = now).toResponse()
        }
    }
}
