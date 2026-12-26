package fr.candelaresi.serelina.ui.contraction

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.ContractionSeriesResponse
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.contractions_number
import fr.candelaresi.serelina.ui.resources.contractions_since
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.listTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** « Depuis 02:15 · 18 contractions · Écart passé de 11 à 5 min » (planche H8.5). */
@Composable
internal fun SeriesSummaryCard(series: ContractionSeriesResponse) = Card(Modifier.fillMaxWidth()) {
    CardLabel(if (series.ongoing) stringResource(Res.string.contractions_since, listTime(series.start)) else periodText(series))
    Text(pluralStringResource(Res.plurals.contractions_number, series.count, series.count), style = Serelina.type.title)
    summaryText(series).ifEmpty { null }?.let { Text(it, style = Serelina.type.body) }
}
