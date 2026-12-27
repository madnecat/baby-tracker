package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.contract.TimerActionRequest
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.api.ApiClient
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.lock_failed
import fr.candelaresi.serelina.ui.resources.lock_unreachable
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString

/** iOS et Android laissent à l'app une trentaine de secondes pour traiter un appui. */
private val TimeLimit = 20.seconds

/** Un téléphone qu'on vient de réveiller n'a pas toujours tout de suite du réseau. */
private val RetryAfter = listOf(1.seconds, 3.seconds)

/** Un appui à la fois : le second d'un double appui part après que la carte a changé. */
private val oneAtATime = Mutex()

/** L'autre parent l'a fait au même moment : relire suffit, la carte montrera ce qu'il en est. */
private val AlreadyDone = setOf(ErrorCode.TIMER_NOT_RUNNING, ErrorCode.TIMER_LIMIT_REACHED, ErrorCode.NOT_FOUND)

/** Ces refus disent que ce compte ne voit plus cette personne. */
private val AccessEnded = setOf(ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)

/**
 * Les boutons de l'écran verrouillé. L'app peut être fermée : le système la relance sans écran, donc sans `AppModel`. Un appui a son
 * propre client, le temps d'agir puis de relire Aujourd'hui ; l'app, si elle est ouverte, suit par le temps réel.
 */
class LockScreenPresses(private val platform: AppPlatform) {
    private val sync = LockScreenSync(platform.lockScreen, platform.settings)

    /** [text] : le `press` du bouton touché. [onDone] : la carte est à jour, le système peut rendormir l'app. */
    fun press(text: String, onDone: () -> Unit) {
        MainScope().launch {
            try {
                handle(text)
            } finally {
                onDone()
            }
        }
    }

    internal suspend fun handle(text: String) {
        val press = LockScreenPress.decode(text) ?: return
        // L'heure de l'appui, pas celle de l'envoi : une contraction ne dure qu'une minute.
        val at = Clock.System.now() + press.serverAheadMillis.milliseconds
        val finished = withTimeoutOrNull(TimeLimit) {
            oneAtATime.withLock { ApiClient(platform).use { sendThenRefresh(press, at, it) } }
        }
        if (finished == null) sync.warn(press.cardId, getString(Res.string.lock_unreachable))
    }

    private suspend fun sendThenRefresh(press: LockScreenPress, at: Instant, client: ApiClient) {
        // Le coffre du téléphone n'a pas répondu : la session n'est pas perdue pour autant.
        if (client.token == null) return sync.warn(press.cardId, getString(Res.string.lock_failed))
        val api = SerelinaApi(client)
        val sent = retrying { api.send(press, at) }.problem
        if (sent != null && sent.refusal !in AlreadyDone) return failed(press, sent)
        when (val today = retrying { api.today(press.owner.householdId, press.owner.personId) }) {
            // Déconnecté pendant l'appui : l'app vient de fermer toutes les cartes, ne pas en rouvrir une.
            is ApiResult.Success -> if (platform.tokens.read() == client.token) refresh(press.owner, today.value)
            is ApiResult.Failure -> when (today.problem.refusal) {
                in AccessEnded -> sync.show(press.owner.personId, at, emptyList())
                else -> failed(press, today.problem)
            }
        }
    }

    private suspend fun refresh(owner: LockScreenOwner, today: TodayResponse) {
        val serverNow = Instant.parse(today.serverNow)
        sync.show(owner.personId, serverNow, LockScreenCards(owner, serverAhead = serverNow - Clock.System.now()).of(today))
    }

    private suspend fun failed(press: LockScreenPress, problem: ApiProblem) = when {
        problem.refusal == ErrorCode.UNAUTHENTICATED -> sync.clear()
        problem == ApiProblem.Unreachable -> sync.warn(press.cardId, getString(Res.string.lock_unreachable))
        else -> sync.warn(press.cardId, getString(Res.string.lock_failed))
    }
}

private suspend fun SerelinaApi.send(press: LockScreenPress, at: Instant): ApiResult<*> = when (press.action) {
    LockScreenPress.START ->
        putEvent(press.owner.householdId, press.eventId, PutEventRequest(press.owner.personId, EventKind.Contraction.code, at.toString()))
    else -> timer(press.owner.householdId, press.eventId, TimerActionRequest(press.action, at.toString(), press.side))
}

/** Refaire le même appel ne compte jamais double (api.md, « Saisies et minuteurs »). */
private suspend fun <T> retrying(call: suspend () -> ApiResult<T>): ApiResult<T> {
    for (wait in RetryAfter) {
        val result = call()
        if (result.problem != ApiProblem.Unreachable) return result
        delay(wait)
    }
    return call()
}
