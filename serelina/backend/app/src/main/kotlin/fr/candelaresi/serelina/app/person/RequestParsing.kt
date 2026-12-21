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

/**
 * Une date `AAAA-MM-JJ` obligatoire. Le format est vérifié avant `LocalDate.parse`, qui accepterait aussi
 * `+6000000-01-01` : PostgreSQL refuserait cette date à l'écriture, et la route répondrait `500` (B-110).
 */
internal fun requiredDateOf(field: String, raw: String): LocalDate =
    raw.takeIf { DATE_FORMAT.matches(it) }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?: invalid(field, "Date must be YYYY-MM-DD")

private val DATE_FORMAT = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
