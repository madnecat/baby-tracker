package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.freezer.FreezerOutcome
import fr.candelaresi.serelina.domain.freezer.FreezerProblem

// Les erreurs des routes du congélateur (B-110 ; docs/v1/api.md, « Codes d'erreur »), comme `EventErrors.kt`.
// Le message ne recopie jamais la valeur reçue.

/** La valeur acceptée par l'objet métier, ou l'erreur de l'API qui correspond au refus. */
internal fun <T> FreezerOutcome<T>.orThrow(): T = when (this) {
    is FreezerOutcome.Accepted -> value
    is FreezerOutcome.Refused -> throw ApiException(refusal.problem.errorCode(), refusal.message, refusal.field)
}

private fun FreezerProblem.errorCode(): ErrorCode = when (this) {
    FreezerProblem.INVALID -> ErrorCode.VALIDATION_FAILED
    FreezerProblem.REFERENCE_TAKEN -> ErrorCode.FREEZER_REFERENCE_TAKEN
    FreezerProblem.NOT_FROZEN -> ErrorCode.FREEZER_BAG_NOT_FROZEN
    FreezerProblem.UNDO_UNAVAILABLE -> ErrorCode.FREEZER_UNDO_UNAVAILABLE
    FreezerProblem.UNKNOWN_BAG -> ErrorCode.NOT_FOUND
}

/** L'interrupteur « Congélateur » du foyer est coupé (`FEATURE_DISABLED`). */
internal fun freezerDisabled() = ApiException(ErrorCode.FEATURE_DISABLED, "The freezer is turned off for this household")
