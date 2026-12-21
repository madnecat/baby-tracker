package fr.candelaresi.serelina.app.contraction

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.domain.EventId

// Lire ce que le client envoie à la route des contractions (B-111), comme `RequestParsing.kt` de la croissance.

/** La série demandée (`?series=`, l'identifiant d'une de ses contractions) ; `null` si absente, `400` si mal formée. */
internal fun seriesIdOf(raw: String?): EventId? =
    raw?.let { parseUuid(it)?.let(::EventId) ?: invalid("series", "series must be the id of a contraction") }
