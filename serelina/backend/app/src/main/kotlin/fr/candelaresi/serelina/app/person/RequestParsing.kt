package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.person.GrowthReference
import fr.candelaresi.serelina.domain.person.Sex
import java.time.LocalDate

// Lire ce que le client envoie aux routes des enfants et des fonctions (B-106), comme `RequestParsing.kt`
// du foyer (B-105). Un identifiant ou une fonction inconnus dans l'adresse répondent `404` ; une valeur mal
// formée dans le corps, `400 VALIDATION_FAILED` avec son champ. Les refus de l'objet métier : `ChildErrors.kt`.

/** La personne visée par l'adresse ; `404` si l'identifiant est absent ou mal formé. */
internal fun personIdOf(raw: String?): PersonId =
    raw?.let(::parseUuid)?.let(::PersonId) ?: throw notFound()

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
