package fr.candelaresi.serelina.domain.freezer

import fr.candelaresi.serelina.domain.FreezerBagId
import java.time.LocalDate

// Les vérifications champ par champ des actions de l'objet métier [Freezer] (B-110 ; api.md « Congélateur »).
// Chacune rend la valeur acceptée ou refuse ([invalid], [refuse]) ; c'est `checked` qui en fait un `FreezerOutcome`.
// Les limites sont les constantes de `Freezer`.

/** La liste de poches d'une décongélation ou de son annulation : de 1 à [Freezer.MAX_BAGS_AT_ONCE], sans doublon. */
internal fun checkIds(ids: List<FreezerBagId>) {
    if (ids.isEmpty() || ids.size > Freezer.MAX_BAGS_AT_ONCE) {
        invalid("bagIds", "bagIds must list between 1 and ${Freezer.MAX_BAGS_AT_ONCE} bags")
    }
    if (ids.toSet().size != ids.size) invalid("bagIds", "bagIds must be distinct")
}

/** La quantité d'une poche : de 1 à [Freezer.MAX_BAG_ML] ml. */
internal fun checkedQuantity(quantityMl: Int): Int =
    quantityMl.takeIf { it in 1..Freezer.MAX_BAG_ML } ?: invalid("quantityMl", "quantityMl must be between 1 and ${Freezer.MAX_BAG_ML}")

/**
 * Un numéro tapé à la main, comme la 0.20 : positif, au plus [Freezer.MAX_REFERENCE_JUMP] au-dessus du plus grand
 * jamais donné, et **jamais celui d'une autre poche**, même décongelée, jetée ou périmée (un numéro ne sert
 * qu'une fois : celui écrit sur une vieille poche oubliée ne prête pas à confusion).
 */
internal fun Freezer.checkedReference(reference: Int, self: FreezerBagId?): Int {
    if (reference !in 1..Freezer.MAX_REFERENCE) invalid("reference", "reference must be a positive whole number")
    val highest = bags.maxOfOrNull { it.reference } ?: 0
    if (reference > highest + Freezer.MAX_REFERENCE_JUMP) {
        invalid("reference", "reference cannot be more than ${Freezer.MAX_REFERENCE_JUMP} above the highest number")
    }
    if (bags.any { it.id != self && it.reference == reference }) {
        refuse(FreezerProblem.REFERENCE_TAKEN, "reference", "This bag number has already been used")
    }
    return reference
}

/** La date limite n'est pas avant la congélation ; [expiryChosen] : elle vient d'être choisie, elle n'est donc pas déjà passée. */
internal fun Freezer.checkDates(frozenOn: LocalDate, expiresOn: LocalDate, expiryChosen: Boolean) {
    if (expiresOn.isBefore(frozenOn)) invalid("expiresOn", "expiresOn cannot be before frozenOn")
    if (expiryChosen && expiresOn.isBefore(today)) invalid("expiresOn", "expiresOn is already in the past")
}

/** La note nettoyée (comme une mesure de croissance) ; vide : pas de note. Texte libre, donnée de santé. */
internal fun cleanNotes(raw: String?): String? {
    val notes = raw?.replace("\r\n", "\n")?.replace('\t', ' ')?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    if (notes.codePointCount(0, notes.length) > Freezer.NOTES_MAX) invalid("notes", "Notes are too long")
    if (notes.any { it.isISOControl() && it != '\n' }) invalid("notes", "Notes contain a control character")
    return notes
}
