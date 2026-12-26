package fr.candelaresi.serelina.ui.contraction

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.ContractionSeriesResponse
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.navigation.ListDetail
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.isBeside
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.child_yesterday
import fr.candelaresi.serelina.ui.resources.contractions_count
import fr.candelaresi.serelina.ui.resources.contractions_since
import fr.candelaresi.serelina.ui.resources.gap_one
import fr.candelaresi.serelina.ui.resources.gap_range
import fr.candelaresi.serelina.ui.resources.length_change
import fr.candelaresi.serelina.ui.resources.length_one
import fr.candelaresi.serelina.ui.resources.series_choose
import fr.candelaresi.serelina.ui.resources.series_gap_change
import fr.candelaresi.serelina.ui.resources.series_gap_one
import fr.candelaresi.serelina.ui.resources.series_length_change
import fr.candelaresi.serelina.ui.resources.series_length_one
import fr.candelaresi.serelina.ui.resources.series_none
import fr.candelaresi.serelina.ui.resources.series_note
import fr.candelaresi.serelina.ui.resources.series_ongoing
import fr.candelaresi.serelina.ui.resources.tab_today
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.longDate
import fr.candelaresi.serelina.ui.time.weekday
import kotlin.time.Instant
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** « Depuis 02:15 · 18 contractions · Écart passé de 11 à 5 min » (planche H8.5). */
@Composable
internal fun SeriesSummaryCard(series: ContractionSeriesResponse) = Card(Modifier.fillMaxWidth()) {
    CardLabel(if (series.ongoing) stringResource(Res.string.contractions_since, listTime(Instant.parse(series.startedAt))) else periodText(series))
    Text(pluralStringResource(Res.plurals.contractions_count, series.count, series.count), style = Serelina.type.title)
    summaryText(series).ifEmpty { null }?.let { Text(it, style = Serelina.type.body) }
}

/** « Écart passé de 11 à 5 min · durée de 40 s à 1 min ». */
@Composable
internal fun summaryText(series: ContractionSeriesResponse): String = listOfNotNull(
    series.gaps?.let { spanText(it.gapChange(), Res.string.series_gap_one, Res.string.series_gap_change) },
    series.durations?.let { spanText(it.lengthChange(), Res.string.series_length_one, Res.string.series_length_change) },
).joinToString(SEPARATOR).replaceFirstChar { it.uppercase() }

/** Les séries d'une personne, dans le Journal (planche H8.6). En moyen et en large, celle choisie est à côté. */
@Composable
internal fun SeriesList(navigator: Navigator, personId: String, contractions: Contractions) {
    val answer = contractions.read()
    ListDetail(placeholder = { if (!answer.value?.series.isNullOrEmpty()) Card(Modifier.fillMaxWidth()) { CardHint(stringResource(Res.string.series_choose)) } }) {
        ScrollingColumn {
            val response = answer.value ?: return@ScrollingColumn NothingYet(answer.problem, contractions::retry)
            StaleNote(Instant.parse(response.serverNow), answer.problem, contractions::retry)
            if (response.series.isEmpty()) Text(stringResource(Res.string.series_none), color = Serelina.colors.text2, style = Serelina.type.body)
            response.series.forEach { series ->
                val screen = Screen.Contractions(personId, series.id)
                SeriesCard(series, navigator.isBeside(screen)) { navigator.open(screen) }
            }
            if (response.series.isNotEmpty()) CardLabel(stringResource(Res.string.series_note))
        }
    }
}

/** Une série du Journal. Celle en cours en couleur de texte, les anciennes atténuées. */
@Composable
private fun SeriesCard(series: ContractionSeriesResponse, selected: Boolean, onOpen: () -> Unit) = Card(
    Modifier.fillMaxWidth().semantics(mergeDescendants = true) { this.selected = selected }
        .then(if (selected) Modifier.border(Sizes.focusLine, Serelina.colors.text, Shapes.card) else Modifier),
    onOpen,
) {
    CardHeader(if (series.ongoing) stringResource(Res.string.series_ongoing, listTime(Instant.parse(series.startedAt))) else periodText(series)) { CardLink() }
    Text(pluralStringResource(Res.plurals.contractions_count, series.count, series.count), style = Serelina.type.title)
    Blocks(series.count, if (series.ongoing) Serelina.colors.data.other else Serelina.colors.text3)
    val facts = if (series.ongoing) listOfNotNull(series.gaps?.let { gapChangeText(it) }, lengthText(series)) else listOfNotNull(
        series.gaps?.let { spanText(it.gapRange(), Res.string.gap_one, Res.string.gap_range) } ?: lengthText(series),
    )
    if (facts.isNotEmpty()) CardLabel(facts.joinToString(SEPARATOR))
}

@Composable
private fun lengthText(series: ContractionSeriesResponse) = series.durations?.let { spanText(it.lengthChange(), Res.string.length_one, Res.string.length_change) }

/** Un bloc par contraction. Trop nombreux pour la largeur, ils se resserrent. */
@Composable
private fun Blocks(count: Int, color: Color) = Canvas(Modifier.fillMaxWidth().height(8.dp)) {
    val step = minOf(13.dp.toPx(), size.width / count)
    val width = step * 0.55f
    repeat(count) { drawRoundRect(color, Offset(it * step, 0f), Size(width, size.height), CornerRadius(minOf(width / 2, 2.dp.toPx()))) }
}

/** « Hier · 21:15 → 22:30 », « Lundi · … », « Mardi 2 déc. · … ». */
@Composable
private fun periodText(series: ContractionSeriesResponse): String {
    val clock = LocalHouseholdClock.current
    val start = Instant.parse(series.startedAt)
    val end = series.endedAt?.let(Instant::parse) ?: start
    val date = clock.local(start).date
    val day = when (date.daysUntil(clock.today())) {
        0 -> stringResource(Res.string.tab_today)
        1 -> stringResource(Res.string.child_yesterday)
        in 2..6 -> weekday(date).replaceFirstChar { it.uppercase() }
        else -> longDate(date, short = true)
    }
    return "$day$SEPARATOR${listTime(start)} → ${listTime(end)}"
}
