package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.ChildProblem
import fr.candelaresi.serelina.domain.person.ChildResult
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.GrowthReference
import fr.candelaresi.serelina.domain.person.Sex
import java.time.LocalDate
import java.util.UUID

// Lire ce que le client envoie aux routes des enfants et des fonctions (B-106), et traduire un refus de
// l'objet métier `Child` en erreur de l'API. Un identifiant ou une fonction inconnus dans l'adresse
// répondent `404` ; une valeur mal formée dans le corps, `400 VALIDATION_FAILED` avec son champ.

/** La personne visée par l'adresse ; `404` si l'identifiant est absent ou mal formé. */
internal fun personIdOf(raw: String?): PersonId =
    raw?.let { runCatching { UUID.fromString(it) }.getOrNull()?.takeIf { id -> id.toString() == it.lowercase() } }
        ?.let(::PersonId) ?: throw notFound()

/** La fonction visée par l'adresse (`…/features/{feature}`) ; `404` si elle n'existe pas. */
internal fun featureOf(raw: String?): Feature = raw?.let(Feature::parse) ?: throw notFound()

internal fun sexOf(raw: String): Sex = Sex.parse(raw) ?: invalid("sex", "Sex must be female, male or unspecified")

internal fun growthReferenceOf(raw: String?): GrowthReference? =
    raw?.let { GrowthReference.parse(it) ?: invalid("growthReference", "Growth reference must be female or male") }

/** Une date `AAAA-MM-JJ`, ou `null` si absente. */
internal fun dateOf(field: String, raw: String?): LocalDate? =
    raw?.let { requiredDateOf(field, it) }

/** Une date `AAAA-MM-JJ` obligatoire. */
internal fun requiredDateOf(field: String, raw: String): LocalDate =
    runCatching { LocalDate.parse(raw) }.getOrNull() ?: invalid(field, "Date must be YYYY-MM-DD")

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
