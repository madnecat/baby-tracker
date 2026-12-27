package fr.candelaresi.serelina.ui.lockscreen

import fr.candelaresi.serelina.contract.ContractionsLastHourCard
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.contraction.about
import fr.candelaresi.serelina.ui.contraction.end
import fr.candelaresi.serelina.ui.contraction.toFiveSeconds
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.SWITCH_SIDE
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.currentSide
import fr.candelaresi.serelina.ui.event.inTimerOrder
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.labelOf
import fr.candelaresi.serelina.ui.event.mainAction
import fr.candelaresi.serelina.ui.event.shortTitle
import fr.candelaresi.serelina.ui.event.timerActions
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.contraction_end
import fr.candelaresi.serelina.ui.resources.event_contraction
import fr.candelaresi.serelina.ui.resources.lock_contraction_averages
import fr.candelaresi.serelina.ui.resources.lock_contraction_since
import fr.candelaresi.serelina.ui.resources.lock_switch_side
import fr.candelaresi.serelina.ui.resources.timer_contraction
import fr.candelaresi.serelina.ui.time.Chrono
import fr.candelaresi.serelina.ui.time.clockText
import fr.candelaresi.serelina.ui.time.loadPreciseDuration
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.Uuid
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString

/** Sans contraction depuis ce temps, la série est finie (C4, api.md). */
private val SeriesEnd = 1.hours

private const val CONTRACTIONS = "contraction"

/**
 * Ce que l'écran verrouillé doit montrer d'une personne, d'après la dernière réponse d'Aujourd'hui (planches H2.5 et H8.7).
 *
 * Seulement les minuteurs lancés par ce compte : rien ne prévient l'autre téléphone quand un minuteur s'arrête, et sa carte
 * mentirait. [serverAhead] : l'avance du serveur sur cet appareil.
 */
internal class LockScreenCards(private val owner: LockScreenOwner, private val serverAhead: Duration) {
    /** `suspend` et non `@Composable` : un appui sur l'écran verrouillé refait la carte sans écran ouvert. */
    suspend fun of(today: TodayResponse): List<WantedCard> {
        val running = today.timers.orEmpty().filter { it.endedAt == null && it.kind != null }.inTimerOrder()
        val contraction = running.find { it.kind == EventKind.Contraction }
        val timers = running.filter { it != contraction && isMine(it) }.map { WantedCard(timer(it), opens = true) }
        val contractions = when {
            contraction != null -> WantedCard(runningContraction(contraction), opens = isMine(contraction))
            else -> today.contractionsLastHour?.let { sinceLastContraction(it, Instant.parse(today.serverNow)) }
        }
        return timers + listOfNotNull(contractions)
    }

    private fun isMine(event: EventResponse) = event.enteredBy == owner.accountId

    private suspend fun timer(event: EventResponse): LockScreenCard {
        val id = cardId(owner.personId, event.id)
        val buttons = event.timerActions.map { button(id, event.id, event.labelOf(it), it.code, main = it == event.mainAction) }
        // Entre Pause et Arrêter, comme sur la planche. En pause, on reprend d'abord.
        val change = event.currentSide?.takeIf { TimerAction.Pause in event.timerActions }?.let {
            val other = if (it == Side.Left) Side.Right else Side.Left
            button(id, event.id, Res.string.lock_switch_side, SWITCH_SIDE, side = other.code)
        }
        val title = event.shortTitle.map { getString(it) }.joinToString(SEPARATOR)
        return card(id, event.kind!!, title, event.chrono, buttons = listOfNotNull(buttons.first().takeIf { buttons.size > 1 }, change, buttons.last()))
    }

    private suspend fun runningContraction(event: EventResponse): LockScreenCard {
        val id = cardId(owner.personId, CONTRACTIONS)
        val end = button(id, event.id, Res.string.contraction_end, TimerAction.Stop.code, main = true)
        return card(id, EventKind.Contraction, getString(Res.string.timer_contraction), event.chrono, buttons = listOf(end))
    }

    /** Entre deux contractions, tant que la série dure : elle ne fait que suivre celle qu'on a commencée sur ce téléphone. */
    private suspend fun sinceLastContraction(contractions: ContractionsLastHourCard, now: Instant): WantedCard? {
        val end = contractions.last?.end?.takeIf { now - it < SeriesEnd } ?: return null
        val id = cardId(owner.personId, CONTRACTIONS)
        val start = button(id, Uuid.random().toString(), Res.string.event_contraction, LockScreenPress.START, main = true)
        val title = getString(Res.string.lock_contraction_since)
        return WantedCard(card(id, EventKind.Contraction, title, Chrono(Duration.ZERO, end), averages(contractions), end + SeriesEnd, listOf(start)), opens = false)
    }

    /** « écart moyen 5 min 30 · 1 min », les mêmes chiffres que dans l'app. */
    private suspend fun averages(contractions: ContractionsLastHourCard): String? {
        val gap = contractions.lastHour.meanGapSeconds?.seconds ?: return null
        val length = contractions.lastHour.meanDurationSeconds?.seconds ?: return null
        return getString(Res.string.lock_contraction_averages, loadPreciseDuration(gap.about()), loadPreciseDuration(length.toFiveSeconds()))
    }

    private fun card(id: String, kind: EventKind, title: String, chrono: Chrono, note: String? = null, staleAt: Instant? = null, buttons: List<LockScreenButton>) =
        LockScreenCard(
            id,
            owner.personName,
            mark = kind.timer.name.lowercase(),
            title,
            zeroAt = chrono.since?.let { (it - chrono.counted).onDevice() } ?: 0,
            pausedTime = if (chrono.since == null) clockText(chrono.counted) else null,
            note,
            staleAt?.onDevice(),
            buttons,
        )

    private suspend fun button(cardId: String, eventId: String, label: StringResource, action: String, side: String? = null, main: Boolean = false) =
        LockScreenButton(getString(label), main, LockScreenPress(owner, cardId, eventId, action, side, serverAhead.inWholeMilliseconds).encode())

    private fun Instant.onDevice(): Long = (this - serverAhead).toEpochMilliseconds()
}
