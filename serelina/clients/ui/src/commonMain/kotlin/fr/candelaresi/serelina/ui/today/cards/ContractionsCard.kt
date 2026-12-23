package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.ContractionsLastHourCard
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.Counter
import fr.candelaresi.serelina.ui.components.Counters
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.contractions_duration
import fr.candelaresi.serelina.ui.resources.contractions_gap
import fr.candelaresi.serelina.ui.resources.contractions_last_hour
import fr.candelaresi.serelina.ui.resources.contractions_series
import fr.candelaresi.serelina.ui.resources.count_contractions
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.preciseDurationText
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** « Dernière heure » des contractions (planche H8.1) : des nombres, sans aucun repère. L'écran vient avec C-211 (Contractions). */
@Composable
internal fun ContractionsCard(contractions: ContractionsLastHourCard, modifier: Modifier = Modifier) = Card(modifier) {
    val hour = contractions.lastHour
    CardHeader(stringResource(Res.string.contractions_last_hour))
    Counters(
        Counter("${hour.count}", pluralStringResource(Res.plurals.count_contractions, hour.count)),
        // Un seul écart, ou aucun : pas de moyenne à donner.
        Counter(hour.meanGapSeconds.orDash(), stringResource(Res.string.contractions_gap)),
        Counter(hour.meanDurationSeconds.orDash(), stringResource(Res.string.contractions_duration)),
        large = true,
    )
    val since = contractions.seriesStartedAt
    val count = contractions.seriesCount
    if (since != null && count != null) {
        CardLabel(pluralStringResource(Res.plurals.contractions_series, count, count, listTime(Instant.parse(since))))
    }
}

@Composable
private fun Long?.orDash(): String = this?.let { preciseDurationText(it.seconds) } ?: "–"
