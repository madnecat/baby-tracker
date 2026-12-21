package fr.candelaresi.serelina.domain.freezer

import fr.candelaresi.serelina.domain.FreezerBagId
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Où en est une poche (base-de-donnees.md, `freezer_bags.status`). « Périmée » n'est jamais écrit par l'API :
 * une poche congelée dont la date limite est passée est **montrée** périmée ([FreezerBag.shownStatus]) ;
 * le statut `expired` en base ne vient que des poches reprises de la 0.20.
 */
enum class BagStatus(val code: String) {
    FROZEN("frozen"),
    USED("used"),
    EXPIRED("expired"),
    DISCARDED("discarded"),
    ;

    companion object {
        /** Lecture de la base (la contrainte CHECK garantit la valeur). */
        fun trusted(code: String): BagStatus = entries.first { it.code == code }
    }
}

/**
 * Une poche de lait congelé (B-110, écrans H5.9 à H5.12) telle que l'objet métier [Freezer] la manipule.
 * [statusAt] : quand elle a été décongelée ou jetée (`null` tant qu'elle est au congélateur, et pour une poche
 * périmée reprise de la 0.20). [notes] : texte libre, donnée de santé, jamais dans les logs.
 */
data class FreezerBag(
    val id: FreezerBagId,
    val reference: Int,
    val quantityMl: Int,
    val frozenOn: LocalDate,
    val expiresOn: LocalDate,
    val status: BagStatus,
    val statusAt: Instant?,
    val notes: String?,
) {
    override fun toString(): String = "FreezerBag(id=$id, reference=$reference, status=$status)"

    /** Encore utilisable : congelée, et sa date limite n'est pas passée (le dernier jour compte). */
    fun isInFreezer(today: LocalDate): Boolean = status == BagStatus.FROZEN && !expiresOn.isBefore(today)

    /** Le statut à afficher : une poche congelée dont la date est passée est montrée périmée. */
    fun shownStatus(today: LocalDate): BagStatus =
        if (status == BagStatus.FROZEN && expiresOn.isBefore(today)) BagStatus.EXPIRED else status

    /** Jours pleins avant la date limite (0 : c'est le dernier jour ; négatif une fois passée). */
    fun daysLeft(today: LocalDate): Int = ChronoUnit.DAYS.between(today, expiresOn).toInt()
}

/** « Congeler une poche » (H2.20, H2.21) : la quantité seule est obligatoire, le serveur propose le reste. */
data class NewBagForm(
    val quantityMl: Int,
    val frozenOn: LocalDate?,
    val expiresOn: LocalDate?,
    val reference: Int?,
    val notes: String?,
) {
    override fun toString(): String = "NewBagForm(quantityMl=$quantityMl)"
}

/**
 * Modifier une poche (H5.10) : un champ absent (`null`) ne change pas. Une note vide efface la note.
 * Changer le jour de congélation sans donner de date limite la recalcule (4 mois), comme la 0.20.
 */
data class BagChanges(
    val quantityMl: Int? = null,
    val frozenOn: LocalDate? = null,
    val expiresOn: LocalDate? = null,
    val reference: Int? = null,
    val notes: String? = null,
) {
    override fun toString(): String = "BagChanges(quantityMl=$quantityMl, reference=$reference)"
}
