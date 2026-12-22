package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.FreezerBagId
import fr.candelaresi.serelina.domain.freezer.BagStatus
import fr.candelaresi.serelina.domain.freezer.Freezer
import fr.candelaresi.serelina.domain.freezer.FreezerBag
import java.time.Instant
import java.time.LocalDate

/** Une poche convertie, avec son auteur et sa date d'écriture dans la 0.20. */
class ConvertedBag(val bag: FreezerBag, val enteredBy: AccountId?, val createdAt: Instant)

/**
 * La 0.20 écrit `expired` pour une poche périmée comme pour une poche jetée. Elle ne périme que les dates passées :
 * une poche `expired` dont la date limite n'est pas encore passée le jour de l'import ([today]) a été jetée. Seule
 * une poche décongelée dit quand elle est sortie, et jamais par qui.
 */
internal fun LegacyBag.convert(enteredBy: AccountId?, today: LocalDate): ConvertedBag {
    val frozen = legacyDate(frozenOn, "frozen_on")
    val expires = legacyDate(expiresOn, "expires_on")
    val legacyStatus = BagStatus.entries.firstOrNull { it.code == status } ?: reject("status : inconnu")
    val bagStatus = if (legacyStatus == BagStatus.EXPIRED && expires >= today) BagStatus.DISCARDED else legacyStatus
    if (expires < frozen) reject("la date limite est avant la congélation")
    if (reference !in 1..Freezer.MAX_REFERENCE) reject("reference : numéro impossible")
    return ConvertedBag(
        FreezerBag(
            id = FreezerBagId.random(),
            reference = reference,
            quantityMl = quantityMl,
            frozenOn = frozen,
            expiresOn = expires,
            status = bagStatus,
            statusAt = usedAt?.takeIf { bagStatus == BagStatus.USED }?.let { legacyInstant(it, "used_at") },
            notes = cleanNote(notes, Freezer.NOTES_MAX),
        ),
        enteredBy,
        legacyInstant(createdAt, "created_at"),
    )
}
