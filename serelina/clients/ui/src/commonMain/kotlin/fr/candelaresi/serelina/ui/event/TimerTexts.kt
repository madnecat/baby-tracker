package fr.candelaresi.serelina.ui.event

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.timer_breastfeeding
import fr.candelaresi.serelina.ui.resources.timer_breastfeeding_paused
import fr.candelaresi.serelina.ui.resources.timer_contraction
import fr.candelaresi.serelina.ui.resources.timer_finish
import fr.candelaresi.serelina.ui.resources.timer_pause
import fr.candelaresi.serelina.ui.resources.timer_resume
import fr.candelaresi.serelina.ui.resources.timer_sleep
import fr.candelaresi.serelina.ui.resources.timer_stop
import fr.candelaresi.serelina.ui.resources.timer_switch
import fr.candelaresi.serelina.ui.resources.timer_wake
import fr.candelaresi.serelina.ui.time.tickingNow
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Ce qu'on fait d'un minuteur. [code] : la valeur de l'API (`TimerActionRequest`). */
internal enum class TimerAction(val code: String) { Pause("pause"), Resume("resume"), SwitchSide("switchSide"), Stop("stop") }

/** Ce qu'on peut faire d'un minuteur, dans l'ordre des planches. Seule une tétée se met en pause et change de côté : l'API n'a rien d'autre. */
internal val EventResponse.timerActions: List<TimerAction>
    get() = when {
        paused -> listOf(TimerAction.Resume, TimerAction.Stop)
        kind == EventKind.Breastfeeding -> listOf(TimerAction.Pause, TimerAction.SwitchSide, TimerAction.Stop)
        else -> listOf(TimerAction.Stop)
    }

/** Celle du bouton plein : reprendre après une pause, sinon arrêter. */
internal val EventResponse.mainAction: TimerAction get() = if (paused) TimerAction.Resume else TimerAction.Stop

/** Deux minuteurs au plus, dans l'ordre d'[EventKind]. Un type inconnu de cette version passe en dernier. */
internal fun List<EventResponse>.inTimerOrder() = sortedBy { it.kind?.ordinal ?: Int.MAX_VALUE }

/** « Tétée en cours · gauche », « Sommeil en cours », « Sortie ». */
@Composable
internal fun timerTitle(event: EventResponse): String = when (event.kind) {
    EventKind.Breastfeeding -> listOfNotNull(
        stringResource(if (event.paused) Res.string.timer_breastfeeding_paused else Res.string.timer_breastfeeding),
        event.currentSide?.let { stringResource(it.label) },
    ).joinToString(SEPARATOR)
    EventKind.Sleep -> stringResource(Res.string.timer_sleep)
    EventKind.Contraction -> stringResource(Res.string.timer_contraction)
    else -> eventName(event, emptyList())
}

/** Plus court, sur les autres onglets : « Tétée · gauche ». */
@Composable
internal fun shortTimerTitle(event: EventResponse): String =
    listOfNotNull(eventName(event, emptyList()), event.currentSide?.let { stringResource(it.label) }).joinToString(SEPARATOR)

/** Ce que dit le bouton qui l'arrête : « Réveil », « Terminer », « Arrêter ». */
@Composable
internal fun stopLabel(event: EventResponse): String = stringResource(
    when (event.kind) {
        EventKind.Sleep -> Res.string.timer_wake
        EventKind.Outing, EventKind.TummyTime -> Res.string.timer_finish
        else -> Res.string.timer_stop
    },
)

/** « G 12 · D 6 min ». Relu à la seconde, comme le chrono : sinon l'un passe la minute avant l'autre. */
@Composable
internal fun sidesText(event: EventResponse, format: StringResource): String {
    val now = tickingNow(1.seconds)
    return stringResource(format, event.timeOn(Side.Left, now).inWholeMinutes, event.timeOn(Side.Right, now).inWholeMinutes)
}

/** Ce que dit le bouton de cette action. */
@Composable
internal fun actionLabel(event: EventResponse, action: TimerAction): String = when (action) {
    TimerAction.Pause -> stringResource(Res.string.timer_pause)
    TimerAction.Resume -> stringResource(Res.string.timer_resume)
    TimerAction.SwitchSide -> stringResource(Res.string.timer_switch)
    TimerAction.Stop -> stopLabel(event)
}
