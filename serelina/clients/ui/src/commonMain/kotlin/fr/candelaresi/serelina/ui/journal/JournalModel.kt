package fr.candelaresi.serelina.ui.journal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.live.LiveResource
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.live.Resource
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Une fenêtre recréée ou un aller-retour dans le détail ne recharge rien. */
private val KEEP_FOLLOWING = 5.seconds

/**
 * Le Journal d'une personne, tenu à jour par le temps réel. Chaque jour, semaine ou mois ouvert est suivi tant qu'un
 * écran le montre ; sa dernière réponse reste ensuite en mémoire, pour y revenir sans attendre.
 */
internal class JournalModel(private val api: SerelinaApi, private val live: LiveUpdates, private val key: PersonKey) : ViewModel(), JournalReader {
    private val answers = mutableMapOf<JournalQuery<*>, StateFlow<Resource<*>>>()
    private val followed = mutableSetOf<LiveResource<*>>()

    override var missed by mutableStateOf<ApiProblem?>(null)
        private set

    override val authors: StateFlow<Map<String, String>> = channelFlow {
        live.resource(this, LiveKind.HOUSEHOLD) { api.household(key.householdId) }.state.collect { send(it) }
    }.map { household -> household.value?.members.orEmpty().associate { it.accountId to it.displayName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_FOLLOWING), emptyMap())

    @Suppress("UNCHECKED_CAST") // Rangée par `follow`, avec le type de sa demande.
    override fun <T> answer(query: JournalQuery<T>): StateFlow<Resource<T>> = answers.getOrPut(query) { follow(query) } as StateFlow<Resource<T>>

    private fun <T> follow(query: JournalQuery<T>): StateFlow<Resource<T>> {
        var last = Resource<T>()
        return channelFlow {
            val resource = live.resource(this, LiveKind.EVENT, LiveKind.MEDICATION, LiveKind.HOUSEHOLD, personId = key.personId, initial = last) { query.load(api, key) }
            followed += resource
            try {
                resource.state.collect {
                    last = it
                    send(it)
                }
            } finally {
                followed -= resource
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(KEEP_FOLLOWING), last)
    }

    /** Après une écriture : relit ce qui est affiché, et attend la réponse. */
    suspend fun refresh() = coroutineScope { followed.toList().forEach { launch { it.refresh() } } }

    override fun retry() {
        missed = null
        followed.forEach { it.reload() }
    }

    fun missed(problem: ApiProblem?) {
        missed = problem
    }
}
