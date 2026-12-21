package fr.candelaresi.serelina.domain.event

/**
 * Pourquoi une saisie ou une action de minuteur est refusée (B-107). Le service en fait l'erreur de l'API
 * (`EventErrors.kt` de l'app) ; [field] est le champ en cause, s'il y en a un (`details.volumeMl`…).
 */
enum class EventProblem {
    /** Un champ manque ou n'a pas le bon format (`VALIDATION_FAILED`). */
    INVALID,

    /** Fin avant le début, ou plus de 5 minutes dans le futur (`EVENT_TIMES_INVALID`). */
    TIMES_INVALID,

    /** Troisième minuteur de la personne, ou deuxième du même type (`TIMER_LIMIT_REACHED`). */
    TIMER_LIMIT_REACHED,

    /** Action sur une saisie déjà terminée (`TIMER_NOT_RUNNING`). */
    TIMER_NOT_RUNNING,
}

/** Un refus de l'objet métier : le problème, son champ, et un message pour le développeur (jamais la valeur reçue). */
data class EventRefusal(val problem: EventProblem, val field: String?, val message: String)

/** Le résultat d'une règle des saisies : accepté, ou refusé avec la raison. */
sealed interface EventOutcome<out T> {
    data class Accepted<T>(val value: T) : EventOutcome<T>

    data class Refused(val refusal: EventRefusal) : EventOutcome<Nothing>
}

/**
 * Levée à l'intérieur du domaine seulement, et rattrapée par [checked] : les règles s'écrivent comme une
 * suite de vérifications, et la frontière du domaine rend un [EventOutcome].
 */
internal class EventRefused(val refusal: EventRefusal) : RuntimeException(refusal.message, null, false, false)

internal fun refuse(problem: EventProblem, field: String?, message: String): Nothing =
    throw EventRefused(EventRefusal(problem, field, message))

internal fun invalid(field: String, message: String): Nothing = refuse(EventProblem.INVALID, field, message)

internal inline fun <T> checked(block: () -> T): EventOutcome<T> = try {
    EventOutcome.Accepted(block())
} catch (e: EventRefused) {
    EventOutcome.Refused(e.refusal)
}
