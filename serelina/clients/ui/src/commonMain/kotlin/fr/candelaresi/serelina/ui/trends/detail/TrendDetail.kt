package fr.candelaresi.serelina.ui.trends.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.child.LocalChildSex
import fr.candelaresi.serelina.ui.child.agreed
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardTitle
import fr.candelaresi.serelina.ui.components.Counters
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.main.nameOf
import fr.candelaresi.serelina.ui.navigation.LocalInSidePane
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.trend_hover
import fr.candelaresi.serelina.ui.resources.trend_hover_point
import fr.candelaresi.serelina.ui.resources.trend_how
import fr.candelaresi.serelina.ui.resources.trend_how_night
import fr.candelaresi.serelina.ui.resources.trend_no_verdict
import fr.candelaresi.serelina.ui.resources.trend_no_verdict_female
import fr.candelaresi.serelina.ui.resources.trend_no_verdict_male
import fr.candelaresi.serelina.ui.resources.trend_temperature_detail
import fr.candelaresi.serelina.ui.resources.trend_touch
import fr.candelaresi.serelina.ui.resources.trend_touch_point
import fr.candelaresi.serelina.ui.resources.trend_without_sides
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.time.longDate
import fr.candelaresi.serelina.ui.trends.PeriodControl
import fr.candelaresi.serelina.ui.trends.TrendData
import fr.candelaresi.serelina.ui.trends.TrendKind
import fr.candelaresi.serelina.ui.trends.TrendPeriod
import fr.candelaresi.serelina.ui.trends.TrendsSession
import fr.candelaresi.serelina.ui.trends.barsOf
import fr.candelaresi.serelina.ui.trends.chart.Bars
import fr.candelaresi.serelina.ui.trends.chart.BubbleText
import fr.candelaresi.serelina.ui.trends.chart.DayAxis
import fr.candelaresi.serelina.ui.trends.chart.Legend
import fr.candelaresi.serelina.ui.trends.chart.TemperatureChart
import fr.candelaresi.serelina.ui.trends.chart.WithBubble
import fr.candelaresi.serelina.ui.trends.chart.bubbleOf
import fr.candelaresi.serelina.ui.trends.chart.chartSemantics
import fr.candelaresi.serelina.ui.trends.chart.chartTouch
import fr.candelaresi.serelina.ui.trends.chart.rememberChartTouch
import fr.candelaresi.serelina.ui.trends.chart.temperatureMarks
import fr.candelaresi.serelina.ui.trends.countersOf
import fr.candelaresi.serelina.ui.trends.dayTextOf
import fr.candelaresi.serelina.ui.trends.headlineOf
import fr.candelaresi.serelina.ui.trends.legendOf
import fr.candelaresi.serelina.ui.trends.shownTrend
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** La carte d'un graphique en grand : la période, le dessin qui se touche, ses trois chiffres, et comment ils sont faits. */
@Composable
internal fun TrendDetail(kind: TrendKind, session: TrendsSession, period: TrendPeriod, onPeriod: (TrendPeriod) -> Unit) {
    val (trends, problem) = shownTrend(session, period, kind)
    if (trends != null) StaleNote(trends.receivedAt, problem, session.reader::retry)
    Card(Modifier.fillMaxWidth()) {
        DetailHeader(kind, period, onPeriod)
        val data = trends?.get(kind) ?: return@Card NothingYet(problem, session.reader::retry)
        if (data.isEmpty) {
            CardHint(headlineOf(data).text)
            // Des tétées sans côté : « rien de noté » serait faux sans le dire.
            return@Card withoutSides(data)?.let { CardLabel(it) } ?: Unit
        }
        val height = if (LocalScreenContext.current.window == WindowClass.Compact) 150.dp else 240.dp
        if (kind == TrendKind.Temperature) TouchableTemperatures(data, height) else TouchableBars(data, height)
        Legend(legendOf(data, session.night))
        Counters(*countersOf(data).toTypedArray(), large = true)
        DetailNotes(data, session)
    }
}

/** Au téléphone, le titre est déjà en haut de l'écran : la période prend toute la largeur. */
@Composable
private fun DetailHeader(kind: TrendKind, period: TrendPeriod, onPeriod: (TrendPeriod) -> Unit) {
    // La courbe de température montre toujours les 48 dernières heures.
    val timeless = !kind.hasPeriod
    if (!LocalInSidePane.current) {
        if (!timeless) PeriodControl(period, onPeriod, Modifier.fillMaxWidth(), fill = true)
        return
    }
    FlowRow(Modifier.fillMaxWidth().padding(bottom = Space.s), Arrangement.SpaceBetween, Arrangement.spacedBy(Space.s), itemVerticalAlignment = Alignment.CenterVertically) {
        CardTitle(stringResource(kind.title))
        if (!timeless) PeriodControl(period, onPeriod) else CardLabel(stringResource(Res.string.trend_temperature_detail))
    }
}

@Composable
private fun TouchableBars(data: TrendData, height: Dp) {
    val bars = barsOf(data) ?: return
    val touch = rememberChartTouch(data.kind, data.dates.first().toString(), data.dates.size)
    val day = touch.shown?.takeIf { it in data.dates.indices }
    val described = (day ?: data.dates.lastIndex).let { BubbleText(longDate(data.dates[it], short = true), dayTextOf(data, it)) }
    val spoken = stringResource(data.kind.label)
    Column(Modifier.chartSemantics(touch, bars.count, spoken, described), Arrangement.spacedBy(Space.xs)) {
        WithBubble(described.takeIf { day != null }, day?.let { it.toFloat() / bars.count..(it + 1f) / bars.count }) {
            Bars(bars, height, Modifier.chartTouch(touch) { x, _ -> (x * bars.count).toInt().coerceIn(0, bars.count - 1) }, highlighted = day)
        }
        DayAxis(data.dates)
    }
}

@Composable
private fun TouchableTemperatures(data: TrendData, height: Dp) {
    val now = currentMinute()
    val marks = remember(data, now) { temperatureMarks(data, now) }
    val touch = rememberChartTouch(data.kind)
    val described = (touch.shown?.let(marks::getOrNull) ?: marks.lastOrNull())?.let { bubbleOf(it) }
    val spoken = stringResource(data.kind.label)
    TemperatureChart(marks, now, height, Modifier.chartSemantics(touch, marks.size, spoken, described), touch)
}

/** « 3 tétées sans répartition, pas comptées ici. » */
@Composable
private fun withoutSides(data: TrendData): String? {
    val count = data.figure("feedsWithoutSides")?.roundToInt()?.takeIf { it > 0 } ?: return null
    return pluralStringResource(Res.plurals.trend_without_sides, count, count)
}

/** D'où viennent les chiffres : une moyenne se comprend mieux quand on sait ce qui n'y est pas. */
@Composable
private fun DetailNotes(data: TrendData, session: TrendsSession) = Column(Modifier.padding(top = Space.s), Arrangement.spacedBy(Space.xs)) {
    val temperature = data.kind == TrendKind.Temperature
    // Une souris peut-être : le survol suffit.
    val compact = LocalScreenContext.current.window == WindowClass.Compact
    val notes = listOfNotNull(
        stringResource(
            if (temperature) (if (compact) Res.string.trend_touch_point else Res.string.trend_hover_point)
            else if (compact) Res.string.trend_touch else Res.string.trend_hover,
        ),
        stringResource(Res.string.trend_how).takeIf { !temperature },
        stringResource(Res.string.trend_how_night).takeIf { data.figure("longestNightSleepMinutes") != null },
        withoutSides(data),
    )
    CardLabel(notes.joinToString(" "))
    val name = nameOf(session.person)
    if (!temperature) CompositionLocalProvider(LocalChildSex provides session.person.childSex) {
        CardLabel(agreed(Res.string.trend_no_verdict_female, Res.string.trend_no_verdict_male, Res.string.trend_no_verdict, name))
    }
}
