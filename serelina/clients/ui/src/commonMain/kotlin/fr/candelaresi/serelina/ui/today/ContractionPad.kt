package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.GiantButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.contraction.Contractions
import fr.candelaresi.serelina.ui.contraction.IntensityChips
import fr.candelaresi.serelina.ui.contraction.SeriesChartCard
import fr.candelaresi.serelina.ui.contraction.end
import fr.candelaresi.serelina.ui.contraction.intensityOf
import fr.candelaresi.serelina.ui.contraction.read
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.barInsets
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.contraction_cancel
import fr.candelaresi.serelina.ui.resources.contraction_end
import fr.candelaresi.serelina.ui.resources.contraction_end_hint
import fr.candelaresi.serelina.ui.resources.contraction_last
import fr.candelaresi.serelina.ui.resources.contraction_start_hint
import fr.candelaresi.serelina.ui.resources.event_contraction
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.agoText
import fr.candelaresi.serelina.ui.time.preciseDurationText
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Au-delà, un bouton plus large n'aide plus le pouce. */
private val PadWidth = 480.dp

/** À partir de là, le grand bouton passe à gauche des cartes (planche 36.4). */
private val BesideWidth = 620.dp

/** Sous cette hauteur (à la taille de texte normale), le bas de l'écran laisserait trop peu de place aux cartes. */
private val RoomyHeight = 340.dp

/** Combien de temps après sa fin on demande l'intensité d'une contraction. */
private val AskFor = 10.minutes

/** Le même bouton démarre puis arrête : le second appui d'un double appui ne compte pas. */
private val DoublePress = 600.milliseconds

/**
 * Aujourd'hui de la personne enceinte : ses [cards], et le très grand bouton, fixe sous elles (planches H8.1 à H8.3). En large, il est à
 * gauche, avec le graphique de la série (planche 36.4). [today] : `null` avant la première réponse.
 */
@Composable
internal fun WithContractionPad(
    today: TodayResponse?,
    now: Instant,
    actions: TodayActions,
    contractions: Contractions,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
    cards: @Composable ColumnScope.() -> Unit,
) = BoxWithConstraints(modifier) {
    val pad = today?.let { PadState(it, now, actions, contractions) }
    if (maxWidth >= BesideWidth) return@BoxWithConstraints Row(horizontalArrangement = Arrangement.spacedBy(Space.l)) {
        ScrollingColumn(Modifier.weight(1f)) {
            if (pad == null) return@ScrollingColumn
            BigButton(pad)
            AskIntensity(pad)
            OngoingChart(contractions, onOpen)
        }
        ScrollingColumn(Modifier.weight(1f), cards)
    }
    // Un grand texte sur un petit écran : la question défile avec les cartes, seul le bouton reste fixe.
    val roomy = maxHeight >= RoomyHeight * LocalDensity.current.fontScale
    Column(Modifier.fillMaxSize()) {
        ScrollingColumn(Modifier.weight(1f)) {
            if (pad != null && !roomy) AskIntensity(pad)
            cards()
        }
        if (pad == null) return@Column
        Column(
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = PadWidth).windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom)).padding(top = Space.m),
        ) {
            if (roomy) AskIntensity(pad, Modifier.padding(bottom = Space.m))
            BigButton(pad)
        }
    }
}

@Immutable
private class PadState(today: TodayResponse, val now: Instant, val actions: TodayActions, val contractions: Contractions) {
    val running = today.timers.orEmpty().find { it.kind == EventKind.Contraction }

    /** La dernière, une fois finie. */
    val last = today.contractionsLastHour?.last?.takeIf { running == null && it.end != null }
}

/** Sans rien ouvrir : la contraction est déjà enregistrée. */
@Composable
private fun AskIntensity(pad: PadState, modifier: Modifier = Modifier) = Appearing(pad.last?.takeIf { pad.now - it.end!! < AskFor }) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s)) {
        IntensityChips(pad.contractions.intensityOf(it)) { intensity -> pad.contractions.choose(it.id, intensity) }
    }
}

/** Toujours au même endroit, du début à la fin. */
@Composable
private fun BigButton(pad: PadState) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    val running = pad.running
    val actions = pad.actions
    var settled by remember { mutableStateOf(running?.id) }
    LaunchedEffect(running?.id) {
        delay(DoublePress)
        settled = running?.id
    }
    GiantButton(
        stringResource(if (running == null) Res.string.event_contraction else Res.string.contraction_end),
        stringResource(if (running == null) Res.string.contraction_start_hint else Res.string.contraction_end_hint),
        {
            when {
                settled != running?.id -> Unit
                running == null -> actions.startContraction()
                else -> actions.timer(running, TimerAction.Stop)
            }
        },
        Modifier.fillMaxWidth(),
        busy = actions.busy == TodayButton.StartContraction || running != null && actions.isBusy(running, TimerAction.Stop),
    )
    // La même hauteur dans les deux cas : le bouton ne bouge pas.
    Box(Modifier.heightIn(min = Sizes.touch), Alignment.Center) {
        when {
            running != null -> TextAction(stringResource(Res.string.contraction_cancel), { actions.cancel(running) }, enabled = actions.busy != TodayButton.Cancel(running.id))
            pad.last != null -> Text(lastText(pad.last, pad), color = Serelina.colors.text2, style = Serelina.type.body, textAlign = TextAlign.Center)
        }
    }
}

/** « Dernière il y a 4 min · 1 min 03 · forte ». « Il y a » se compte depuis sa fin. */
@Composable
private fun lastText(last: ContractionResponse, pad: PadState): String = listOfNotNull(
    stringResource(Res.string.contraction_last, agoText(last.end!!, pad.now)),
    last.durationSeconds?.let { preciseDurationText(it.seconds) },
    pad.contractions.intensityOf(last)?.let { stringResource(it.label).lowercase() },
).joinToString(SEPARATOR)

@Composable
private fun OngoingChart(contractions: Contractions, onOpen: (() -> Unit)?) {
    val response = contractions.read().value ?: return
    val series = response.selected?.takeIf { it.summary.ongoing } ?: return
    SeriesChartCard(series, Instant.parse(response.serverNow), onOpen)
}
