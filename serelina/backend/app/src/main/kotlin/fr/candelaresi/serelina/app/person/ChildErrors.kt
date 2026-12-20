package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.person.ChildProblem
import fr.candelaresi.serelina.domain.person.ChildResult

// Les erreurs des routes des enfants (B-106 ; docs/v1/api.md, « Codes d'erreur ») : un refus de l'objet
// métier `Child` devient `409 ALREADY_BORN` ou `400 VALIDATION_FAILED` avec son champ, comme
// `HouseholdErrors.kt` pour le foyer (B-105). Le message ne recopie jamais la valeur reçue.

/** L'enfant accepté par l'objet métier, ou l'erreur de l'API qui dit pourquoi il est refusé. */
internal fun ChildResult.orThrow() = when (this) {
    is ChildResult.Valid -> child
    is ChildResult.Invalid -> throw problem.toApiException()
}

private fun ChildProblem.toApiException(): ApiException = when (this) {
    ChildProblem.ALREADY_BORN -> ApiException(ErrorCode.ALREADY_BORN, "This child is already born")
    else -> ApiException(ErrorCode.VALIDATION_FAILED, message(), field)
}

private fun ChildProblem.message(): String = when (this) {
    ChildProblem.NAME_REQUIRED -> "A born child needs a name"
    ChildProblem.NAME_TOO_LONG -> "Name is too long"
    ChildProblem.NAME_INVALID -> "Name contains a control character"
    ChildProblem.DATE_REQUIRED -> "Give a birth date or a due date"
    ChildProblem.TWO_DATES -> "Give a birth date or a due date, not both"
    ChildProblem.BIRTH_IN_FUTURE -> "Birth date cannot be in the future"
    ChildProblem.DUE_DATE_OUT_OF_RANGE -> "Due date must be between 6 weeks ago and 10 months ahead"
    ChildProblem.USE_BIRTH -> "Record a birth with the birth route"
    ChildProblem.DUE_DATE_AFTER_BIRTH -> "A born child has no due date to change"
    ChildProblem.ALREADY_BORN -> "This child is already born"
}
