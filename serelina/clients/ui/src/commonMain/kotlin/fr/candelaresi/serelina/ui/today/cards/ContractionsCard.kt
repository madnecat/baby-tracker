package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.ContractionsLastHourCard
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.components.TimerText
import fr.candelaresi.serelina.ui.components.TimerTitle
import fr.candelaresi.serelina.ui.contraction.WindowCounters
import fr.candelaresi.serelina.ui.contraction.gapChangeText
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.timerTitle
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.contraction_since_previous
import fr.candelaresi.serelina.ui.resources.contractions_last_hour
import fr.candelaresi.serelina.ui.resources.contractions_series
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.chronoText
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.preciseDurationText
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** « Dernière heure » des contractions (planche H8.1) : des nombres, sans aucun repère. [onOpen] : la vue contractions. */
@Composable
internal fun ContractionsCard(contractions: ContractionsLastHourCard, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) = Card(modifier, onOpen) {
    CardHeader(stringResource(Res.string.contractions_last_hour), end = if (onOpen == null) null else ({ CardLink() }))
    WindowCounters(contractions.lastHour)
    val since = contractions.seriesStartedAt
    val count = contractions.seriesCount
    if (since != null && count != null) {
        val series = pluralStringResource(Res.plurals.contractions_series, count, count, listTime(Instant.parse(since)))
        CardLabel(listOfNotNull(series, contractions.seriesGaps?.let { gapChangeText(it) }).joinToString(SEPARATOR))
    }
}

/** « Contraction en cours » (planche H8.2). Sans bouton : le grand, en bas de l'écran, l'arrête. [last] : la même, telle que le serveur la place dans sa série. */
@Composable
internal fun RunningContractionCard(running: EventResponse, last: ContractionResponse?, modifier: Modifier = Modifier) = Card(modifier.fillMaxWidth()) {
    TimerTitle(TimerKind.Contraction, timerTitle(running))
    TimerText(chronoText(running.chrono), Serelina.type.timer, Serelina.colors.text)
    // La première d'une série n'a pas de précédente.
    last?.takeIf { it.id == running.id }?.gapSeconds?.let { CardLabel(stringResource(Res.string.contraction_since_previous, preciseDurationText(it.seconds))) }
}
