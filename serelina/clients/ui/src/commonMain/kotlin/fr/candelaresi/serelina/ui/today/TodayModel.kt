package fr.candelaresi.serelina.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.contract.TimerActionRequest
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Sans avis du temps réel, le temps qui passe change quand même l'écran : le prochain sommeil, la plage de nuit. */
private val REFRESH_EVERY = 5.minutes

/** Une fiche, dans un foyer : ce que demandent les appels d'Aujourd'hui. */
internal data class PersonKey(val householdId: String, val personId: String)

/**
 * « Aujourd'hui » d'une personne, tenu à jour par le temps réel. [timeZone] : le fuseau du foyer.
 *
 * Un seul bouton à la fois : un double appui sur « Arrêter » ne part pas deux fois. Après une écriture réussie, l'écran
 * se recharge sans attendre l'avis du serveur.
 */
internal class TodayModel(private val api: SerelinaApi, live: LiveUpdates, private val key: PersonKey, timeZone: TimeZone) :
    ViewModel(), TodayActions {
    private val suggestion = NightAndNapsSuggestion(api, key)

    /** L'échec du dernier bouton touché. */
    var refused by mutableStateOf<ApiProblem?>(null)
        private set

    /** L'heure du serveur, mesurée à chaque réponse. */
    var clock by mutableStateOf(HouseholdClock(timeZone))
        private set

    private var acting = false

    /** Le départ d'une tétée : le même identifiant à chaque essai, tant qu'aucun n'a abouti. */
    private var feedId: String? = null

    // En dernier : la première réponse peut arriver tout de suite, et cale l'heure ci-dessus.
    private val answer = live.resource(viewModelScope, LiveKind.EVENT, LiveKind.MEDICATION, LiveKind.FREEZER, LiveKind.HOUSEHOLD) {
        api.today(key.householdId, key.personId).also { if (it is ApiResult.Success) sync(it.value) }
    }

    val today = answer.state

    /** À lancer tant que l'écran est visible. */
    suspend fun refreshWhileVisible() {
        while (true) {
            delay(REFRESH_EVERY)
            answer.reload()
        }
    }

    override fun retry() {
        refused = null
        answer.reload()
    }

    override fun timer(event: EventResponse, action: TimerAction) = act { api.timer(key.householdId, event.id, TimerActionRequest(action.code)) }

    override fun startFeed(side: Side) = act {
        val id = feedId ?: Uuid.random().toString().also { feedId = it }
        val details = buildJsonObject { put("firstSide", side.code) }
        val feed = PutEventRequest(key.personId, EventKind.Breastfeeding.code, clock.now().toString(), details = details)
        api.putEvent(key.householdId, id, feed).also { if (it.problem != ApiProblem.Unreachable) feedId = null }
    }

    override fun answerSuggestion(accept: Boolean) = act { suggestion.answer(accept) }

    private fun sync(today: TodayResponse) {
        clock = clock.syncedWith(Instant.parse(today.serverNow))
    }

    private fun act(call: suspend () -> ApiResult<*>) {
        if (acting) return
        acting = true
        viewModelScope.launch {
            val problem = call().problem
            // Un autre téléphone l'a déjà arrêté : ce n'est pas un échec, l'écran était juste en retard.
            refused = problem.takeUnless { it.refusal in AlreadyDone }
            answer.reload()
            acting = false
        }
    }
}

private val AlreadyDone = setOf(ErrorCode.NOT_FOUND, ErrorCode.TIMER_NOT_RUNNING)
