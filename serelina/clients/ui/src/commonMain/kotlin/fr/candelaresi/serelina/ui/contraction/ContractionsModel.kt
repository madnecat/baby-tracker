package fr.candelaresi.serelina.ui.contraction

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.live.LiveAnswers
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Les contractions d'une personne, tenues à jour par le temps réel. [refreshToday] relit Aujourd'hui et attend la réponse ;
 * [todayRead] dit de quand date celle qu'il affiche.
 */
internal class ContractionsModel(
    private val api: SerelinaApi,
    live: LiveUpdates,
    private val key: PersonKey,
    private val refreshToday: suspend () -> Unit,
    private val todayRead: () -> String?,
) : ViewModel(), Contractions {
    private class Failure(val problem: ApiProblem, val todayRead: String?)

    private val answers = LiveAnswers(viewModelScope, live, LiveKind.EVENT, personId = key.personId)

    override var chosen by mutableStateOf(emptyMap<String, Intensity?>())
        private set

    private var failure by mutableStateOf<Failure?>(null)

    /** Une lecture d'Aujourd'hui qui réussit ensuite l'efface : l'écran est de nouveau vrai. */
    override val refused get() = failure?.takeIf { it.todayRead == todayRead() }?.problem

    /** Une à la fois, dans l'ordre des appuis. */
    private val sending = Mutex()

    // Une liste d'une valeur : `null` (la plus récente) n'est pas une clé.
    override fun answer(seriesId: String?): StateFlow<Resource<ContractionsResponse>> =
        answers.answer(listOf(seriesId)) { api.contractions(key.householdId, key.personId, seriesId) }

    /** Ne bloque rien : la contraction suivante peut commencer pendant l'envoi. Se raviser compte, le dernier appui l'emporte. */
    override fun choose(contractionId: String, intensity: Intensity?) {
        fun isLastChoice() = contractionId in chosen && chosen[contractionId] == intensity
        chosen = chosen + (contractionId to intensity)
        failure = null
        viewModelScope.launch {
            sending.withLock {
                if (!isLastChoice()) return@withLock
                val details = buildJsonObject { put("intensity", intensity?.code) }
                val problem = api.patchEvent(key.householdId, contractionId, PatchEventRequest(details = details)).problem
                refreshToday()
                // Annulée entre-temps sur un autre téléphone : il n'y a plus rien à dire.
                if (problem != null && problem.refusal != ErrorCode.NOT_FOUND) failure = Failure(problem, todayRead())
                answers.refresh()
                if (isLastChoice()) chosen = chosen - contractionId
            }
        }
    }

    override fun reload() = answers.reload()
}
