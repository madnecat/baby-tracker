package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.freezer.BagStatus
import fr.candelaresi.serelina.domain.freezer.Freezer
import fr.candelaresi.serelina.domain.freezer.FreezerBag
import java.time.Instant

/** Une poche convertie, avec son auteur et sa date d'écriture dans la 0.20. */
class ConvertedBag(val bag: FreezerBag, val enteredBy: AccountId?, val createdAt: Instant)

/**
 * Une poche passe telle quelle : `expired` reste `expired` (la 0.20 ne distingue pas périmée et jetée), et seule une
 * poche décongelée dit quand elle est sortie. Qui l'a décongelée n'est pas noté dans la 0.20.
 */
internal fun LegacyBag.convert(enteredBy: AccountId?): ConvertedBag {
    val bagStatus = BagStatus.entries.firstOrNull { it.code == status } ?: reject("status : inconnu")
    val frozen = legacyDate(frozenOn, "frozen_on")
    val expires = legacyDate(expiresOn, "expires_on")
    if (expires < frozen) reject("la date limite est avant la congélation")
    if (reference !in 1..Freezer.MAX_REFERENCE) reject("reference : numéro impossible")
    val note = cleanNote(notes)
    if (note != null && codePoints(note) > Freezer.NOTES_MAX) reject("notes : plus de ${Freezer.NOTES_MAX} caractères")
    return ConvertedBag(
        FreezerBag(
            id = FreezerBagId.random(),
            reference = reference,
            quantityMl = quantityMl,
            frozenOn = frozen,
            expiresOn = expires,
            status = bagStatus,
            statusAt = usedAt?.takeIf { bagStatus == BagStatus.USED }?.let { legacyInstant(it, "used_at") },
            notes = note,
        ),
        enteredBy,
        legacyInstant(createdAt, "created_at"),
    )
}
