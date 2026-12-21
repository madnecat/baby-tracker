package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.event.EventOutcome
import fr.candelaresi.serelina.domain.event.EventProblem

// Les erreurs des routes des saisies (B-107 ; docs/v1/api.md, « Codes d'erreur ») : un refus de l'objet
// métier (`Event`, `Timer`) devient l'erreur de l'API, avec son champ. Le message ne recopie jamais la valeur reçue.

/** La valeur acceptée par l'objet métier, ou l'erreur de l'API qui dit pourquoi elle est refusée. */
internal fun <T> EventOutcome<T>.orThrow(): T = when (this) {
    is EventOutcome.Accepted -> value
    is EventOutcome.Refused -> throw ApiException(refusal.problem.errorCode(), refusal.message, refusal.field)
}

private fun EventProblem.errorCode(): ErrorCode = when (this) {
    EventProblem.INVALID -> ErrorCode.VALIDATION_FAILED
    EventProblem.TIMES_INVALID -> ErrorCode.EVENT_TIMES_INVALID
    EventProblem.TIMER_LIMIT_REACHED -> ErrorCode.TIMER_LIMIT_REACHED
    EventProblem.TIMER_NOT_RUNNING -> ErrorCode.TIMER_NOT_RUNNING
}

internal fun featureDisabled() = ApiException(ErrorCode.FEATURE_DISABLED, "This type of entry is turned off for this person", "type")

internal fun eventIdConflict() =
    ApiException(ErrorCode.EVENT_ID_CONFLICT, "This entry id is already used for another person or type")
