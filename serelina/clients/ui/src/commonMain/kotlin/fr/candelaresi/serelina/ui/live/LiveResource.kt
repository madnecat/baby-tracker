package fr.candelaresi.serelina.ui.live

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.event.kind
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Ce qu'un écran affiche. Ni [value] ni [problem] : le premier chargement est en cours.
 *
 * Les deux à la fois : on montre encore la dernière réponse, et on dit qu'elle n'a pas pu être rafraîchie.
 */
internal data class Resource<out T>(val value: T? = null, val problem: ApiProblem? = null)

/**
 * La réponse d'un appel, tenue à jour par le temps réel. Se crée par [LiveUpdates.resource].
 *
 * @param initial la dernière réponse connue, montrée en attendant.
 * @param concerns les avis qui changent cette réponse. `ready` compte toujours : pendant une coupure, on a pu en manquer.
 */
internal class LiveResource<T>(
    scope: CoroutineScope,
    notices: Flow<LiveNotice>,
    concerns: (LiveNotice) -> Boolean,
    initial: Resource<T> = Resource(),
    private val load: suspend () -> ApiResult<T>,
) {
    private val current = MutableStateFlow(initial)
    val state: StateFlow<Resource<T>> = current.asStateFlow()

    /** Une seule place : dix avis pendant un chargement n'en déclenchent qu'un de plus. */
    private val requests = Channel<Unit>(Channel.CONFLATED)

    /** Une lecture à la fois : une réponse ancienne n'écrase jamais une plus récente. */
    private val reading = Mutex()

    init {
        scope.launch { notices.filter { it.kind == LiveKind.READY || concerns(it) }.collect { reload() } }
        scope.launch {
            for (request in requests) refresh()
        }
        reload()
    }

    /** À appeler après une écriture réussie (le temps réel peut être coupé) et par « Réessayer ». */
    fun reload() {
        requests.trySend(Unit)
    }

    /** Pareil, mais attend la nouvelle réponse : un bouton reste occupé jusqu'à ce que l'écran soit à jour. */
    suspend fun refresh() = reading.withLock { current.value = current.value.after(load()) }
}

private fun <T> Resource<T>.after(result: ApiResult<T>): Resource<T> = when (result) {
    is ApiResult.Success -> Resource(result.value)
    // Plus le droit de la voir, ou plus rien à voir : ne pas la garder à l'écran.
    is ApiResult.Failure -> if (result.problem.endsAccess) Resource(problem = result.problem) else copy(problem = result.problem)
}

private val ApiProblem.endsAccess: Boolean
    get() = this is ApiProblem.Refused && code in setOf(ErrorCode.UNAUTHENTICATED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
