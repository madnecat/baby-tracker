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
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Le code d'API du changement de côté d'une tétée. */
internal const val SWITCH_SIDE = "switchSide"

/** Les boutons d'un minuteur ; changer de côté se choisit à part. [code] : la valeur de l'API (`TimerActionRequest`). */
internal enum class TimerAction(val code: String) { Pause("pause"), Resume("resume"), Stop("stop") }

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

/** Plus court, sur les autres onglets : « Tétée · gauche », « Tétée en pause · gauche ». */
@Composable
internal fun shortTimerTitle(event: EventResponse): String =
    event.shortTitle.map { stringResource(it) }.joinToString(SEPARATOR).ifEmpty { event.type }

/** Les morceaux de [shortTimerTitle], que l'écran verrouillé lit hors de tout écran. Vide : un type inconnu de cette version. */
internal val EventResponse.shortTitle: List<StringResource>
    get() = listOfNotNull(if (paused) Res.string.timer_breastfeeding_paused else kind?.label, currentSide?.label)

/** Ce que dit le bouton qui l'arrête : « Réveil », « Terminer », « Arrêter ». */
@Composable
internal fun stopLabel(event: EventResponse): String = actionLabel(event, TimerAction.Stop)

/** Ce que dit le bouton de cette action. */
@Composable
internal fun actionLabel(event: EventResponse, action: TimerAction): String = stringResource(event.labelOf(action))

/** Le même texte, à lire hors de tout écran. */
internal fun EventResponse.labelOf(action: TimerAction): StringResource = when (action) {
    TimerAction.Pause -> Res.string.timer_pause
    TimerAction.Resume -> Res.string.timer_resume
    TimerAction.Stop -> when (kind) {
        EventKind.Sleep -> Res.string.timer_wake
        EventKind.Outing, EventKind.TummyTime -> Res.string.timer_finish
        else -> Res.string.timer_stop
    }
}
