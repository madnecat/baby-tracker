package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondTimer
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TimerCard
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.eventName
import fr.candelaresi.serelina.ui.event.inTimerOrder
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.paused
import fr.candelaresi.serelina.ui.event.pausedSince
import fr.candelaresi.serelina.ui.event.sidesText
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.stopLabel
import fr.candelaresi.serelina.ui.event.timerTitle
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.night_since
import fr.candelaresi.serelina.ui.resources.timer_pause
import fr.candelaresi.serelina.ui.resources.timer_resume
import fr.candelaresi.serelina.ui.resources.timer_sides
import fr.candelaresi.serelina.ui.resources.timer_switch
import fr.candelaresi.serelina.ui.time.chronoText
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.today.TodayActions
import kotlin.time.Duration
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** Au-delà, les boutons ne s'étirent plus : sur une carte large, ils restent sous le chrono (planches H9.2 et H9.4). */
private val ButtonsMaxWidth = 480.dp

/** Le minuteur en cours, et un second en plus petit s'il y en a deux (planches H1.3 et H1.4). */
@Composable
internal fun TimersCard(timers: List<EventResponse>, now: Instant, actions: TodayActions, modifier: Modifier = Modifier) {
    val ordered = timers.inTimerOrder()
    val main = ordered.firstOrNull() ?: return
    TimerCard(
        main.kind?.timer ?: TimerKind.Other,
        timerTitle(main),
        chronoText(main.chrono),
        modifier.fillMaxWidth(),
        info = timerInfo(main, now),
        paused = main.paused,
        second = if (ordered.size < 2) null else ({
            ordered.drop(1).forEach { SecondRunningTimer(it, actions) }
        }),
        actionsModifier = Modifier.widthIn(max = ButtonsMaxWidth),
    ) { TimerButtons(main, actions) }
}

/** « G 12 · D 6 min », « endormie à 15:20 », « depuis 3 min » en pause. */
@Composable
private fun timerInfo(event: EventResponse, now: Instant): String? = when (event.kind) {
    EventKind.Breastfeeding -> event.pausedSince?.takeIf { event.paused }
        ?.let { stringResource(Res.string.night_since, durationText((now - it).coerceAtLeast(Duration.ZERO))) }
        ?: sidesText(event, Res.string.timer_sides)
    EventKind.Sleep -> asleepAt(event.start)
    else -> null
}

/** Les boutons d'un minuteur. Seule une tétée se met en pause et change de côté : l'API n'a rien d'autre. */
@Composable
internal fun TimerButtons(event: EventResponse, actions: TodayActions, size: ButtonSize = ButtonSize.Card) {
    val act = { action: TimerAction -> { actions.timer(event, action) } }
    when {
        event.paused -> {
            PrimaryButton(stringResource(Res.string.timer_resume), act(TimerAction.Resume), size = size)
            SecondaryButton(stopLabel(event), act(TimerAction.Stop), size = size)
        }
        event.kind == EventKind.Breastfeeding -> {
            SecondaryButton(stringResource(Res.string.timer_pause), act(TimerAction.Pause), size = size)
            SecondaryButton(stringResource(Res.string.timer_switch), act(TimerAction.SwitchSide), size = size)
            PrimaryButton(stopLabel(event), act(TimerAction.Stop), size = size)
        }
        else -> PrimaryButton(stopLabel(event), act(TimerAction.Stop), size = size)
    }
}

/** Le second minuteur : son chrono et un seul bouton. */
@Composable
internal fun SecondRunningTimer(event: EventResponse, actions: TodayActions) = SecondTimer(
    event.kind?.timer ?: TimerKind.Other,
    eventName(event, emptyList()),
    chronoText(event.chrono),
    action = { SecondaryButton(stopLabel(event), { actions.timer(event, TimerAction.Stop) }, size = ButtonSize.Card) },
)
