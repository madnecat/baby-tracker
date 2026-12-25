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
import fr.candelaresi.serelina.ui.live.KeepFollowing
import fr.candelaresi.serelina.ui.live.LiveAnswers
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Le Journal d'une personne, tenu à jour par le temps réel. Chaque jour, semaine ou mois ouvert est suivi tant qu'un
 * écran le montre ; sa dernière réponse reste ensuite en mémoire, pour y revenir sans attendre.
 */
internal class JournalModel(private val api: SerelinaApi, live: LiveUpdates, private val key: PersonKey) : ViewModel(), JournalReader {
    private val answers = LiveAnswers(viewModelScope, live, LiveKind.EVENT, LiveKind.MEDICATION, LiveKind.HOUSEHOLD, personId = key.personId)

    override var missed by mutableStateOf<ApiProblem?>(null)
        private set

    override val authors: StateFlow<Map<String, String>> = channelFlow {
        live.resource(this, LiveKind.HOUSEHOLD) { api.household(key.householdId) }.state.collect { send(it) }
    }.map { household -> household.value?.members.orEmpty().associate { it.accountId to it.displayName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(KeepFollowing), emptyMap())

    override fun <T> answer(query: JournalQuery<T>): StateFlow<Resource<T>> = answers.answer(query) { query.load(api, key) }

    /** Après une écriture : relit ce qui est affiché, et attend la réponse. */
    suspend fun refresh() {
        answers.refresh()
    }

    override fun retry() {
        missed = null
        answers.reload()
    }

    fun missed(problem: ApiProblem?) {
        missed = problem
    }
}
