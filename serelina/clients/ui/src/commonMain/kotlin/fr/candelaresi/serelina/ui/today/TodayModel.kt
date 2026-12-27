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
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.SWITCH_SIDE
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.time.HouseholdClock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Sans avis du temps réel, le temps qui passe change quand même l'écran : le prochain sommeil, la plage de nuit. */
private val REFRESH_EVERY = 5.minutes

/**
 * « Aujourd'hui » d'une personne, tenu à jour par le temps réel. [timeZone] : le fuseau du foyer.
 *
 * Un seul bouton à la fois, jusqu'à ce que l'écran soit rechargé : un double appui sur « Arrêter » ne part pas deux
 * fois, et on ne touche jamais un bouton déjà périmé.
 */
internal class TodayModel(private val api: SerelinaApi, live: LiveUpdates, private val key: PersonKey, timeZone: TimeZone) :
    ViewModel(), TodayActions {
    private val suggestion = NightAndNapsSuggestion(api, key)

    /** L'échec du dernier bouton touché. La lecture suivante qui réussit l'efface : l'écran est de nouveau vrai. */
    var refused by mutableStateOf<ApiProblem?>(null)
        private set

    /** L'heure du serveur, mesurée à chaque réponse. */
    var clock by mutableStateOf(HouseholdClock(timeZone))
        private set

    override var busy by mutableStateOf<TodayButton?>(null)
        private set

    /** Sans tolérance, pour ce qui part au serveur : il refuse un minuteur qui commence dans le futur. */
    var exactClock = clock
        private set

    override var endedFeed by mutableStateOf<EventResponse?>(null)
        private set

    /** Le départ d'une tétée ou d'une contraction : le même identifiant à chaque essai, tant qu'aucun n'a abouti. */
    private var startedId: String? = null

    /** La fin d'une contraction est l'heure de l'appui, même s'il faut réessayer : elle ne dure qu'une minute. */
    private var stoppedAt: Pair<String, Instant>? = null

    // En dernier : la première réponse peut arriver tout de suite, et cale l'heure ci-dessus.
    private val answer = live.resource(viewModelScope, LiveKind.EVENT, LiveKind.MEDICATION, LiveKind.FREEZER, LiveKind.HOUSEHOLD, personId = key.personId) {
        api.today(key.householdId, key.personId).also { if (it is ApiResult.Success) received(it.value) }
    }

    val today = answer.state

    /** À lancer tant que l'écran est visible. Revenir sur une personne après un moment la recharge tout de suite. */
    suspend fun refreshWhileVisible() {
        val age = today.value.value?.let { clock.now() - Instant.parse(it.serverNow) } ?: Duration.ZERO
        delay(REFRESH_EVERY - age)
        while (true) {
            answer.reload()
            delay(REFRESH_EVERY)
        }
    }

    /** Relit Aujourd'hui, et attend la réponse ou l'échec. Au retour dans l'app, sans attendre que le temps réel se reconnecte. */
    suspend fun refresh() = answer.refresh()

    /** L'heure à écrire dans une saisie, jamais en avance sur le serveur. */
    fun exactNow(): Instant = exactClock.now()

    override fun retry() {
        refused = null
        answer.reload()
    }

    override fun timer(event: EventResponse, action: TimerAction) =
        act(TodayButton.Timer(event.id, action)) {
            val at = if (action == TimerAction.Stop && event.kind == EventKind.Contraction) stopTime(event) else null
            api.timer(key.householdId, event.id, TimerActionRequest(action.code, at?.toString())).also {
                if (it.problem != ApiProblem.Unreachable) stoppedAt = null
                if (it is ApiResult.Success && action == TimerAction.Stop && event.kind == EventKind.Breastfeeding) endedFeed = it.value
            }
        }

    private fun stopTime(event: EventResponse): Instant {
        val pressed = stoppedAt?.takeIf { it.first == event.id }?.second ?: maxOf(exactNow(), event.start)
        stoppedAt = event.id to pressed
        return pressed
    }

    override fun endedFeedShown() {
        endedFeed = null
    }

    override fun switchSide(event: EventResponse, side: Side) {
        val change = TodayButton.SwitchSide(event.id, side)
        // Ce minuteur change déjà de côté : le dernier côté touché partira juste après (voir [act]).
        if ((busy as? TodayButton.SwitchSide)?.eventId == event.id) {
            busy = change
            return
        }
        act(change) {
            val wanted = (busy as? TodayButton.SwitchSide ?: change).side
            api.timer(key.householdId, event.id, TimerActionRequest(SWITCH_SIDE, side = wanted.code))
        }
    }

    override fun startFeed(side: Side) = act(TodayButton.StartFeed(side)) { start(EventKind.Breastfeeding, buildJsonObject { put("firstSide", side.code) }) }

    override fun startContraction() = act(TodayButton.StartContraction) { start(EventKind.Contraction) }

    override fun cancel(event: EventResponse) = act(TodayButton.Cancel(event.id)) { api.deleteEvent(key.householdId, event.id) }

    private suspend fun start(kind: EventKind, details: JsonObject = JsonObject(emptyMap())): ApiResult<EventResponse> {
        val result = sendStart(kind, details)
        // Un essai resté sans réponse avait abouti, et ce minuteur est déjà fini : en démarrer un vrai.
        return if ((result as? ApiResult.Success)?.value?.endedAt != null) sendStart(kind, details) else result
    }

    private suspend fun sendStart(kind: EventKind, details: JsonObject): ApiResult<EventResponse> {
        val id = startedId ?: Uuid.random().toString().also { startedId = it }
        val timer = PutEventRequest(key.personId, kind.code, exactClock.now().toString(), details = details)
        return api.putEvent(key.householdId, id, timer).also { if (it.problem != ApiProblem.Unreachable) startedId = null }
    }

    override fun answerSuggestion(accept: Boolean) = act(TodayButton.Suggestion(accept)) { suggestion.answer(accept) }

    private fun received(today: TodayResponse) {
        val serverNow = Instant.parse(today.serverNow)
        clock = clock.syncedWith(serverNow)
        exactClock = clock.measuredBy(serverNow)
        if (today.timers.orEmpty().any { it.id == startedId }) startedId = null
        if (busy == null) refused = null
    }

    private fun contractionRuns() = today.value.value?.timers.orEmpty().any { it.kind == EventKind.Contraction }

    private fun act(button: TodayButton, call: suspend () -> ApiResult<*>) {
        if (busy != null) return
        busy = button
        viewModelScope.launch {
            do {
                val sent = busy
                val problem = call().problem
                // Un autre téléphone l'a déjà arrêté : ce n'est pas un échec, l'écran était juste en retard.
                refused = problem.takeUnless { it.refusal in AlreadyDone }
                answer.refresh()
                // L'autre parent a appuyé au même moment : la contraction tourne, c'est ce qui était voulu.
                if (problem.refusal == ErrorCode.TIMER_LIMIT_REACHED && button == TodayButton.StartContraction && contractionRuns()) refused = null
            } while (busy != sent)
            busy = null
        }
    }
}

private val AlreadyDone = setOf(ErrorCode.NOT_FOUND, ErrorCode.TIMER_NOT_RUNNING)
