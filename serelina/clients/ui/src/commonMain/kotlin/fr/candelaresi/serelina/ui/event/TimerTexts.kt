package fr.candelaresi.serelina.ui.event

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.navigation.RunningTimer
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.timer_breastfeeding
import fr.candelaresi.serelina.ui.resources.timer_breastfeeding_paused
import fr.candelaresi.serelina.ui.resources.timer_contraction
import fr.candelaresi.serelina.ui.resources.timer_finish
import fr.candelaresi.serelina.ui.resources.timer_sleep
import fr.candelaresi.serelina.ui.resources.timer_stop
import fr.candelaresi.serelina.ui.resources.timer_wake
import fr.candelaresi.serelina.ui.time.tickingNow
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Ce qu'on fait d'un minuteur. [code] : la valeur de l'API (`TimerActionRequest`). */
internal enum class TimerAction(val code: String) { Pause("pause"), Resume("resume"), SwitchSide("switchSide"), Stop("stop") }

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

/** Son rappel sur les autres onglets. */
@Composable
internal fun reminderOf(event: EventResponse) =
    RunningTimer(event.id, event.kind?.timer ?: TimerKind.Other, shortTimerTitle(event), event.chrono)

/** « G 12 · D 6 min ». Relu à la seconde, comme le chrono : sinon l'un passe la minute avant l'autre. */
@Composable
internal fun sidesText(event: EventResponse, format: StringResource): String {
    val now = tickingNow(1.seconds)
    return stringResource(format, event.timeOn(Side.Left, now).inWholeMinutes, event.timeOn(Side.Right, now).inWholeMinutes)
}
