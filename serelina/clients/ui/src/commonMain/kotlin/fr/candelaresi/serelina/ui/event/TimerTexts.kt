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
import fr.candelaresi.serelina.ui.resources.timer_wake
import org.jetbrains.compose.resources.stringResource

/** Ce qu'on fait d'un minuteur. [code] : la valeur de l'API (`TimerActionRequest`). */
internal enum class TimerAction(val code: String) { Pause("pause"), Resume("resume"), SwitchSide("switchSide"), Stop("stop") }

/** Les boutons d'un minuteur, dans l'ordre des planches. Seule une tétée se met en pause ; elle change de côté par ses deux tuiles. */
internal val EventResponse.timerActions: List<TimerAction>
    get() = when {
        paused -> listOf(TimerAction.Resume, TimerAction.Stop)
        kind == EventKind.Breastfeeding -> listOf(TimerAction.Pause, TimerAction.Stop)
        else -> listOf(TimerAction.Stop)
    }

/** Celle du bouton plein : reprendre après une pause, sinon arrêter. */
internal val EventResponse.mainAction: TimerAction get() = if (paused) TimerAction.Resume else TimerAction.Stop

/** Deux minuteurs au plus, dans l'ordre d'[EventKind]. Un type inconnu de cette version passe en dernier. */
internal fun List<EventResponse>.inTimerOrder() = sortedBy { it.kind?.ordinal ?: Int.MAX_VALUE }

/** « Tétée en cours », « Sommeil en cours », « Sortie ». Le côté d'une tétée est sur ses tuiles. */
@Composable
internal fun timerTitle(event: EventResponse): String = when (event.kind) {
    EventKind.Breastfeeding -> stringResource(if (event.paused) Res.string.timer_breastfeeding_paused else Res.string.timer_breastfeeding)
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

/** Ce que dit le bouton de cette action. Changer de côté n'en a pas : ce sont les tuiles. */
@Composable
internal fun actionLabel(event: EventResponse, action: TimerAction): String = when (action) {
    TimerAction.Pause -> stringResource(Res.string.timer_pause)
    TimerAction.Resume -> stringResource(Res.string.timer_resume)
    TimerAction.SwitchSide -> error("no button for switchSide")
    TimerAction.Stop -> stopLabel(event)
}
