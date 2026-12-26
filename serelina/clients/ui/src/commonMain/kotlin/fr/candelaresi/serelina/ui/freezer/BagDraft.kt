package fr.candelaresi.serelina.ui.freezer

import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable

/** Le lait se garde 4 mois au congélateur, comme le compte le serveur. */
internal const val KEEP_MONTHS = 4

/** Au plus 10 numéros d'avance : au-delà, le serveur y voit une faute de frappe. */
private const val REFERENCE_AHEAD = 9

/** Le serveur n'accepte pas plus long. */
private const val NOTE_MAX_LENGTH = 200

/**
 * La saisie d'une poche. [reference], [expiresOn] : `null` tant qu'on ne les change pas, ils suivent alors le numéro
 * suivant et la date de congélation. Les dates sont en ISO, pour l'état sauvegardé.
 */
@Serializable
internal data class BagDraft(val quantityMl: Int, val frozenOn: LocalDate, val otherDay: Boolean = false, val reference: Int? = null, val expiresOn: LocalDate? = null) {
    val expiry: LocalDate get() = expiresOn ?: frozenOn.plus(KEEP_MONTHS, DateTimeUnit.MONTH)

    /** Une date limite choisie avant la congélation, ou déjà passée, ne tient plus quand le jour change. */
    fun frozenOn(day: LocalDate, other: Boolean, today: LocalDate) = copy(frozenOn = day, otherDay = other, expiresOn = expiresOn?.takeIf { it >= maxOf(day, today) })

    /** Déjà périmée le jour où on la note : le serveur la refuserait. */
    fun expired(today: LocalDate) = expiry < today

    fun toRequest(nextReference: Int, note: String) = CreateFreezerBagRequest(
        quantityMl,
        frozenOn.toString(),
        expiry.toString(),
        reference ?: nextReference,
        note.trim().take(NOTE_MAX_LENGTH).ifEmpty { null },
    )

    /** Pour corriger la poche [ownReference] : tous ses champs, et une note vide efface l'ancienne. */
    fun toChanges(ownReference: Int, note: String) =
        UpdateFreezerBagRequest(quantityMl, frozenOn.toString(), expiry.toString(), reference ?: ownReference, note.trim().take(NOTE_MAX_LENGTH))

    companion object {
        /** Sa date limite ne suit la congélation que si personne ne l'a choisie. */
        fun of(bag: FreezerBagResponse): BagDraft {
            val draft = BagDraft(bag.quantityMl, LocalDate.parse(bag.frozenOn))
            return draft.copy(expiresOn = LocalDate.parse(bag.expiresOn).takeIf { it != draft.expiry })
        }

        val Quantities = 1..500

        /** Les numéros qu'accepte le serveur. */
        fun references(next: Int) = 1..next + REFERENCE_AHEAD
    }
}
