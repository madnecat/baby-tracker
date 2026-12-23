package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ErrorCode

/**
 * La réponse d'un appel : la valeur, ou ce qui l'a empêché. Un appel ne lève jamais d'exception : le compilateur
 * oblige l'écran à traiter l'échec, qu'un `try` oublié laisserait planter.
 */
internal sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val problem: ApiProblem) : ApiResult<Nothing>
}

/** Pourquoi un appel a échoué. L'écran choisit son texte d'après ces cas (`problemText` pour les plus courants). */
internal sealed interface ApiProblem {
    /** Pas de réseau, serveur éteint ou trop lent. Une écriture a pu passer quand même. */
    data object Unreachable : ApiProblem

    /**
     * Le serveur a refusé.
     *
     * @property code `null` : un code que cette version de l'app ne connaît pas, ou une erreur qui ne vient pas de l'API.
     * @property field le champ en cause, s'il y en a un.
     * @property requestId à citer quand on signale un problème : il retrouve l'appel dans les logs du serveur.
     */
    data class Refused(val code: ErrorCode?, val status: Int, val field: String? = null, val requestId: String? = null) : ApiProblem

    /** Une réponse que l'app ne sait pas lire. */
    data object Unreadable : ApiProblem
}

internal val ApiResult<*>.problem: ApiProblem? get() = (this as? ApiResult.Failure)?.problem

/** Le code d'un refus du serveur ; `null` pour les autres échecs et les codes inconnus de cette version. */
internal val ApiProblem?.refusal: ErrorCode? get() = (this as? ApiProblem.Refused)?.code

/** Transforme la valeur d'un succès, comme `Select` en LINQ. */
internal inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(value))
    is ApiResult.Failure -> this
}
