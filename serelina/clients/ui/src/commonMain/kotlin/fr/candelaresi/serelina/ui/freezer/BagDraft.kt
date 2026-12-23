package fr.candelaresi.serelina.ui.freezer

import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable

/** Le lait se garde 4 mois au congélateur, comme le compte le serveur. */
internal const val KEEP_MONTHS = 4

/** Au plus 10 numéros d'avance : au-delà, le serveur y voit une faute de frappe. */
private const val REFERENCE_AHEAD = 9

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
        note.trim().ifEmpty { null },
    )

    companion object {
        val Quantities = 1..500

        /** Les numéros qu'accepte le serveur. */
        fun references(next: Int) = 1..next + REFERENCE_AHEAD
    }
}
