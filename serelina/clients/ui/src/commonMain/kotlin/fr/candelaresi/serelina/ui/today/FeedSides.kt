package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.SideTile
import fr.candelaresi.serelina.ui.components.SideTileState
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.currentSide
import fr.candelaresi.serelina.ui.event.paused
import fr.candelaresi.serelina.ui.event.timeOn
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.event_running
import fr.candelaresi.serelina.ui.resources.night_start_feed
import fr.candelaresi.serelina.ui.resources.side_suggested
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.tickingNow
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.stringResource

// Le côté d'une tétée. Pendant qu'elle tourne, toucher l'autre côté y passe ; toucher celui en cours ne fait rien, même
// deux fois de suite. En pause, on choisit de quel côté reprendre.

/** Le jour, dans la carte du minuteur : « Gauche · 8 min », « Droite · 0 min ». */
@Composable
internal fun FeedSideSelector(event: EventResponse, actions: TodayActions, modifier: Modifier = Modifier) {
    val shown = shownSide(event, actions)
    SegmentedControl(
        Side.entries.map { stringResource(it.tile) + SEPARATOR + timeOn(event, it) },
        selectedIndex = Side.entries.indexOf(shown),
        onSelect = { if (Side.entries[it] != shown) actions.switchSide(event, Side.entries[it]) },
        modifier = modifier.fillMaxWidth(),
        fill = true,
    )
}

/** La nuit, les mêmes en gros boutons. */
@Composable
internal fun FeedSideTiles(event: EventResponse, actions: TodayActions) {
    val shown = shownSide(event, actions)
    SideTiles(Modifier.selectableGroup()) { side ->
        val time = timeOn(event, side)
        SideTile(
            stringResource(side.tile),
            if (side == shown && !event.paused) time + SEPARATOR + stringResource(Res.string.event_running) else time,
            if (side != shown) SideTileState.Other else if (event.paused) SideTileState.Paused else SideTileState.Chosen,
            onClick = { if (side != shown) actions.switchSide(event, side) },
            selected = side == shown,
        )
    }
}

/**
 * Démarrer une tétée en un appui, d'un côté ou de l'autre. [suggested] : `null`, aucun n'est mis en avant. [starting] :
 * celui qu'on vient de toucher.
 */
@Composable
internal fun StartFeedTiles(suggested: Side?, starting: Side?, onStart: (Side) -> Unit) = SideTiles { side ->
    SideTile(
        stringResource(side.tile),
        if (side == suggested) stringResource(Res.string.side_suggested) else null,
        if (side == suggested) SideTileState.Chosen else SideTileState.Other,
        onClick = { onStart(side) },
        clickLabel = stringResource(Res.string.night_start_feed),
        busy = side == starting,
    )
}

@Composable
private fun SideTiles(modifier: Modifier = Modifier, tile: @Composable (Side) -> Unit) =
    EqualRow(modifier.fillMaxWidth(), gap = 10.dp) { Side.entries.forEach { tile(it) } }

/** Le côté touché s'affiche tout de suite : la réponse du serveur le confirme, ou un refus le ramène en disant pourquoi. */
private fun shownSide(event: EventResponse, actions: TodayActions): Side? =
    (actions.busy as? TodayButton.SwitchSide)?.takeIf { it.eventId == event.id }?.side ?: event.currentSide

/** Relu à la seconde, comme le chrono : sinon l'un passe la minute avant l'autre. */
@Composable
private fun timeOn(event: EventResponse, side: Side) = durationText(event.timeOn(side, tickingNow(1.seconds)))
