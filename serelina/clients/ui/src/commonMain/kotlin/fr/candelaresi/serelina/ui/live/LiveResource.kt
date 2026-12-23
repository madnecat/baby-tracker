package fr.candelaresi.serelina.ui.live

import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

/**
 * Ce qu'un écran affiche. Ni [value] ni [problem] : le premier chargement est en cours.
 *
 * Les deux à la fois : on montre encore la dernière réponse, et on dit qu'elle n'a pas pu être rafraîchie.
 */
internal data class Resource<out T>(val value: T? = null, val problem: ApiProblem? = null)

/**
 * La réponse d'un appel, tenue à jour par le temps réel. À créer dans le `ViewModel` de l'écran, avec son
 * `viewModelScope`.
 *
 * @param concerns les avis qui changent cette réponse. `ready` compte toujours : pendant une coupure, on a pu en manquer.
 */
internal class LiveResource<T>(
    scope: CoroutineScope,
    notices: Flow<LiveNotice>,
    concerns: (LiveNotice) -> Boolean,
    private val load: suspend () -> ApiResult<T>,
) {
    private val current = MutableStateFlow(Resource<T>())
    val state: StateFlow<Resource<T>> = current.asStateFlow()

    /** Une seule place : dix avis pendant un chargement n'en déclenchent qu'un de plus. */
    private val requests = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch { notices.filter { it.kind == LiveKind.READY || concerns(it) }.collect { reload() } }
        scope.launch {
            for (request in requests) current.value = current.value.after(load())
        }
        reload()
    }

    /** À appeler après une écriture réussie (le temps réel peut être coupé) et par « Réessayer ». */
    fun reload() {
        requests.trySend(Unit)
    }
}

private fun <T> Resource<T>.after(result: ApiResult<T>): Resource<T> = when (result) {
    is ApiResult.Success -> Resource(result.value)
    is ApiResult.Failure -> copy(problem = result.problem)
}
