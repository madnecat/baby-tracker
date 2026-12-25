package fr.candelaresi.serelina.ui.trends

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.ShortestColumns
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.growth.GrowthCard
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.ListDetail
import fr.candelaresi.serelina.ui.navigation.LocalBesideDetail
import fr.candelaresi.serelina.ui.navigation.LocalInSidePane
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_sliders_horizontal
import fr.candelaresi.serelina.ui.resources.nochild_trends_text
import fr.candelaresi.serelina.ui.resources.trends_customize
import fr.candelaresi.serelina.ui.resources.trends_customize_detail
import fr.candelaresi.serelina.ui.resources.trends_none
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.Age
import fr.candelaresi.serelina.ui.time.ageText
import fr.candelaresi.serelina.ui.time.currentDay
import fr.candelaresi.serelina.ui.today.columnsFor
import fr.candelaresi.serelina.ui.trends.detail.TrendDetail
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Où mènent les Tendances. */
@Immutable
internal class TrendsDoors(val onOpen: (TrendKind) -> Unit, val onMeasure: () -> Unit, val onCustomize: () -> Unit)

/**
 * Les Tendances (planches H4.1 à H4.3) : les graphiques choisis, l'un sous l'autre, ou en deux colonnes (planche H10.1).
 * En large, leurs chiffres à gauche et l'un d'eux en grand à droite (planche H10.2).
 */
@Composable
internal fun TrendsScreen(navigator: Navigator, session: TrendsSession, period: TrendPeriod, onPeriod: (TrendPeriod) -> Unit) {
    val person = session.person
    val birth = person.birthDate?.let(LocalDate::parse)
    val overline = listOfNotNull(nameOf(person), birth?.let { ageText(Age.of(it, currentDay())) }).joinToString(SEPARATOR)
    val doors = TrendsDoors(
        onOpen = { navigator.open(if (it == TrendKind.Growth) Screen.Growth else Screen.TrendChart(it)) },
        onMeasure = { navigator.openPanel(Panel.Measure(person.id)) },
        onCustomize = { navigator.open(Screen.CustomizeTrends) },
    )
    val (trends, problem) = shownTrends(session, period)
    AppScreen(stringResource(Tab.Trends.label), overline) {
        if (trends == null) return@AppScreen ScrollingColumn {
            // Hors connexion, cette période n'est pas là, mais une autre l'est peut-être.
            PeriodControl(period, onPeriod, Modifier.fillMaxWidth(), fill = true)
            NothingYet(problem, session.reader::retry)
        }
        // La croissance a son propre écran, avec ses mesures (planche H10.4).
        val charts = trends.charts.map { it.kind }.filter { it != TrendKind.Growth }
        val opened = (navigator.current as? Screen.TrendChart)?.kind ?: charts.firstOrNull()
        ListDetail(
            detailWeight = 1.7f,
            placeholder = {
                if (opened != null) CompositionLocalProvider(LocalInSidePane provides true) {
                    ScrollingColumn { TrendDetail(opened, session, period, onPeriod) }
                }
            },
        ) {
            ScrollingColumn {
                StaleNote(trends.receivedAt, problem, session.reader::retry)
                if (LocalBesideDetail.current) TrendRows(trends, session, opened, doors)
                else TrendCards(trends, session, period, onPeriod, doors)
            }
        }
    }
}

/** Les cartes, dans l'ordre choisi, et « Personnaliser » en bas. */
@Composable
private fun TrendCards(trends: Trends, session: TrendsSession, period: TrendPeriod, onPeriod: (TrendPeriod) -> Unit, doors: TrendsDoors) {
    if (trends.charts.any { it.kind.hasPeriod }) PeriodControl(period, onPeriod, Modifier.fillMaxWidth(), fill = true)
    SuggestionPlace(trends, session)
    if (trends.charts.isEmpty()) Card(Modifier.fillMaxWidth()) {
        CardTitle(stringResource(Res.string.trends_none))
        CardHint(stringResource(Res.string.nochild_trends_text))
    }
    val captioned = trends.charts.firstWithAverage()
    BoxWithConstraints {
        val columns = columnsFor(maxWidth).coerceAtMost(2)
        val gap = if (columns == 1) Space.m else Space.l
        ShortestColumns(columns, gap) {
            trends.charts.forEach { data ->
                key(data.kind) {
                    Box(Modifier.padding(bottom = gap)) {
                        if (data.kind == TrendKind.Growth) GrowthCard(session.growth, { doors.onOpen(TrendKind.Growth) }, doors.onMeasure)
                        else TrendCard(data, captioned == data.kind, session.night, session.nextSide) { doors.onOpen(data.kind) }
                    }
                }
            }
            CustomizeRow(trends, doors.onCustomize)
        }
    }
}

/** Un seul graphique possible : rien à choisir. */
@Composable
internal fun CustomizeRow(trends: Trends, onClick: () -> Unit) {
    if (trends.available.size < 2) return
    ListCard {
        val detail = stringResource(Res.string.trends_customize_detail)
        ListRow(stringResource(Res.string.trends_customize), detail = detail, icon = Res.drawable.ic_sliders_horizontal, onClick = onClick)
    }
}
