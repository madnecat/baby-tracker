package fr.candelaresi.serelina.domain.freezer

/**
 * Pourquoi une action sur le congélateur est refusée (B-110). Le service en fait l'erreur de l'API
 * (`FreezerErrors.kt` de l'app), comme `EventProblem` pour les saisies.
 */
enum class FreezerProblem {
    /** Un champ manque, sort de sa plage ou n'a pas le bon format (`VALIDATION_FAILED`, avec le champ). */
    INVALID,

    /** Le numéro est déjà celui d'une poche encore congelée (`FREEZER_REFERENCE_TAKEN`). */
    REFERENCE_TAKEN,

    /** Modifier, jeter ou décongeler une poche qui n'est plus au congélateur (`FREEZER_BAG_NOT_FROZEN`). */
    NOT_FROZEN,

    /** Annuler une décongélation : poche pas décongelée, plus d'une heure après, ou date limite passée (`FREEZER_UNDO_UNAVAILABLE`). */
    UNDO_UNAVAILABLE,

    /** Une poche de la liste n'existe pas dans ce foyer (`NOT_FOUND`). */
    UNKNOWN_BAG,
}

/** Un refus de l'objet métier : le problème, son champ, et un message pour le développeur (jamais la valeur reçue). */
data class FreezerRefusal(val problem: FreezerProblem, val field: String?, val message: String)

/** Le résultat d'une règle du congélateur : accepté, ou refusé avec la raison. */
sealed interface FreezerOutcome<out T> {
    data class Accepted<T>(val value: T) : FreezerOutcome<T>

    data class Refused(val refusal: FreezerRefusal) : FreezerOutcome<Nothing>
}

/**
 * Levée à l'intérieur du domaine seulement, et rattrapée par [checked] : les règles s'écrivent comme une
 * suite de vérifications, et la frontière du domaine rend un [FreezerOutcome].
 */
internal class FreezerRefused(val refusal: FreezerRefusal) : RuntimeException(refusal.message, null, false, false)

internal fun refuse(problem: FreezerProblem, field: String?, message: String): Nothing =
    throw FreezerRefused(FreezerRefusal(problem, field, message))

internal fun invalid(field: String, message: String): Nothing = refuse(FreezerProblem.INVALID, field, message)

internal inline fun <T> checked(block: () -> T): FreezerOutcome<T> = try {
    FreezerOutcome.Accepted(block())
} catch (e: FreezerRefused) {
    FreezerOutcome.Refused(e.refusal)
}
