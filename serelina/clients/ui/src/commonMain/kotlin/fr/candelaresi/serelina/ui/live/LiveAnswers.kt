package fr.candelaresi.serelina.ui.live

import fr.candelaresi.serelina.ui.api.ApiResult
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Une fenêtre recréée ou un aller-retour dans le détail ne recharge rien. */
internal val KeepFollowing = 5.seconds

/**
 * Les réponses d'un onglet, une par demande (un jour, une période…). Chacune est tenue à jour tant qu'un écran la montre ;
 * la dernière reste ensuite en mémoire, pour y revenir sans attendre. [kinds], [personId] : voir [LiveUpdates.resource].
 */
internal class LiveAnswers(private val scope: CoroutineScope, private val live: LiveUpdates, private vararg val kinds: String, private val personId: String? = null) {
    private val answers = mutableMapOf<Any, StateFlow<Resource<*>>>()
    private val followed = mutableSetOf<LiveResource<*>>()

    /** [query] : la clé de la réponse. La même donne toujours le même type. */
    @Suppress("UNCHECKED_CAST")
    fun <T> answer(query: Any, load: suspend () -> ApiResult<T>): StateFlow<Resource<T>> = answers.getOrPut(query) { follow(load) } as StateFlow<Resource<T>>

    private fun <T> follow(load: suspend () -> ApiResult<T>): StateFlow<Resource<T>> {
        var last = Resource<T>()
        return channelFlow {
            val resource = live.resource(this, *kinds, personId = personId, initial = last, load = load)
            followed += resource
            try {
                resource.state.collect {
                    last = it
                    send(it)
                }
            } finally {
                followed -= resource
            }
        }.stateIn(scope, SharingStarted.WhileSubscribed(KeepFollowing), last)
    }

    /** Après une écriture : relit ce qui est affiché, et attend la réponse. Faux : une lecture au moins a échoué. */
    suspend fun refresh(): Boolean {
        val shown = followed.toList()
        coroutineScope { shown.forEach { launch { it.refresh() } } }
        return shown.all { it.state.value.problem == null }
    }

    /** Pareil, sans attendre. */
    fun reload() = followed.forEach { it.reload() }
}
