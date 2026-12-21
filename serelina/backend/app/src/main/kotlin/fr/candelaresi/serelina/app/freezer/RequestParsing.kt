package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.app.person.dateOf
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.FreezerBagIdsRequest
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.freezer.BagChanges
import fr.candelaresi.serelina.domain.freezer.Freezer
import fr.candelaresi.serelina.domain.freezer.NewBagForm

// Lire ce que le client envoie aux routes du congélateur (B-110), comme `RequestParsing.kt` de la croissance.
// Les règles (plages, numéros, dates) sont dans l'objet métier `Freezer` ; ici, seulement les formats.

/** La poche visée par l'adresse ; `404` si l'identifiant est absent ou mal formé. */
internal fun bagIdOf(raw: String?): FreezerBagId = raw?.let(::parseUuid)?.let(::FreezerBagId) ?: throw notFound()

/** Les poches d'une décongélation ou de son annulation ; `400` si un identifiant est mal formé. */
internal fun FreezerBagIdsRequest.ids(): List<FreezerBagId> {
    // Le nombre d'abord : une liste de mille identifiants n'est pas lue pour rien.
    if (bagIds.isEmpty() || bagIds.size > Freezer.MAX_BAGS_AT_ONCE) {
        invalid("bagIds", "bagIds must list between 1 and ${Freezer.MAX_BAGS_AT_ONCE} bags")
    }
    return bagIds.map { raw -> parseUuid(raw)?.let(::FreezerBagId) ?: invalid("bagIds", "bagIds must be bag ids") }
}

/** La cible de « Décongeler du lait » (`?targetMl=`) ; `400` si absente ou pas un nombre entier. */
internal fun targetMlOf(raw: String?): Int = raw?.toIntOrNull() ?: invalid("targetMl", "targetMl must be a whole number of ml")

internal fun CreateFreezerBagRequest.toForm() = NewBagForm(
    quantityMl = quantityMl,
    frozenOn = dateOf("frozenOn", frozenOn),
    expiresOn = dateOf("expiresOn", expiresOn),
    reference = reference,
    notes = notes,
)

internal fun UpdateFreezerBagRequest.toChanges() = BagChanges(
    quantityMl = quantityMl,
    frozenOn = dateOf("frozenOn", frozenOn),
    expiresOn = dateOf("expiresOn", expiresOn),
    reference = reference,
    notes = notes,
)
