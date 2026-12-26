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
import fr.candelaresi.serelina.ui.resources.contractions_number
import fr.candelaresi.serelina.ui.resources.gap_one
import fr.candelaresi.serelina.ui.resources.gap_range
import fr.candelaresi.serelina.ui.resources.series_choose
import fr.candelaresi.serelina.ui.resources.series_none
import fr.candelaresi.serelina.ui.resources.series_note
import fr.candelaresi.serelina.ui.resources.series_ongoing
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Les séries d'une personne, dans le Journal (planche H8.6). En moyen et en large, celle choisie est à côté. */
@Composable
internal fun SeriesList(navigator: Navigator, personId: String, contractions: Contractions) {
    val answer = contractions.read()
    ListDetail(placeholder = { if (!answer.value?.series.isNullOrEmpty()) Card(Modifier.fillMaxWidth()) { CardHint(stringResource(Res.string.series_choose)) } }) {
        ScrollingColumn {
            val response = answer.value ?: return@ScrollingColumn NothingYet(answer.problem, contractions::reload)
            if (response.series.any { it.ongoing }) ReloadEveryMinute(contractions)
            StaleNote(Instant.parse(response.serverNow), answer.problem, contractions::reload)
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
    CardHeader(if (series.ongoing) stringResource(Res.string.series_ongoing, listTime(series.start)) else periodText(series)) { CardLink() }
    Text(pluralStringResource(Res.plurals.contractions_number, series.count, series.count), style = Serelina.type.title)
    Blocks(series.count, if (series.ongoing) Serelina.colors.data.other else Serelina.colors.text3)
    val facts = if (series.ongoing) listOfNotNull(series.gaps?.let { gapChangeText(it) }, lengthText(series)) else listOfNotNull(
        series.gaps?.let { spanText(it.gapRange(), Res.string.gap_one, Res.string.gap_range) } ?: lengthText(series),
    )
    if (facts.isNotEmpty()) CardLabel(facts.joinToString(SEPARATOR))
}

/** Un bloc par contraction. Trop nombreux pour la largeur, ils se resserrent. */
@Composable
private fun Blocks(count: Int, color: Color) = Canvas(Modifier.fillMaxWidth().height(8.dp)) {
    val step = minOf(13.dp.toPx(), size.width / count)
    val width = step * 0.55f
    repeat(count) { drawRoundRect(color, Offset(it * step, 0f), Size(width, size.height), CornerRadius(minOf(width / 2, 2.dp.toPx()))) }
}
