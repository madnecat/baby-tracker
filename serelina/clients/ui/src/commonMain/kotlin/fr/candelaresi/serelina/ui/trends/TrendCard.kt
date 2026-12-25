package fr.candelaresi.serelina.ui.trends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.trend_caption
import fr.candelaresi.serelina.ui.resources.trend_next_side
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.NightRange
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.trends.chart.Bars
import fr.candelaresi.serelina.ui.trends.chart.DayAxis
import fr.candelaresi.serelina.ui.trends.chart.Legend
import fr.candelaresi.serelina.ui.trends.chart.SidesBar
import fr.candelaresi.serelina.ui.trends.chart.TemperatureChart
import fr.candelaresi.serelina.ui.trends.chart.temperatureMarks
import org.jetbrains.compose.resources.stringResource

/** La hauteur des barres dans la liste (planche H4.1). */
private val ListHeight = 96.dp

/** Un graphique dans la liste : son chiffre et ses barres ; toute la carte ouvre le détail. [captioned] : elle explique le trait en pointillés. */
@Composable
internal fun TrendCard(data: TrendData, captioned: Boolean, night: NightRange?, nextSide: Side?, modifier: Modifier = Modifier, onOpen: () -> Unit) = Card(modifier.fillMaxWidth(), onOpen) {
    CardHeader(stringResource(data.kind.label)) { CardLink() }
    val sides = data.figure("leftPercent").takeIf { data.kind == TrendKind.BreastSides && !data.isEmpty }
    // La barre des côtés écrit déjà ses deux chiffres.
    if (sides != null) SidesBar(sides) else HeadlineText(headlineOf(data))
    if (data.isEmpty) return@Card
    // Dessinés, et déjà dits par le chiffre au-dessus.
    if (sides == null) Column(Modifier.clearAndSetSemantics {}, Arrangement.spacedBy(Space.xs)) {
        val bars = barsOf(data)
        if (bars != null) {
            Bars(bars, ListHeight)
            DayAxis(data.dates)
        } else if (data.kind == TrendKind.Temperature) TemperatureChart(temperatureMarks(data), currentMinute(), ListHeight)
    }
    if (sides == null) Legend(legendOf(data, night))
    else if (nextSide != null) CardLabel(stringResource(Res.string.trend_next_side, stringResource(nextSide.label)))
    if (captioned) Text(stringResource(Res.string.trend_caption), color = Serelina.colors.text2, style = Serelina.type.caption)
}

/** « 13 h 20 en moyenne · 6 sommeils par jour ». */
@Composable
internal fun HeadlineText(headline: Headline) = if (headline.value == null) CardHint(headline.text) else {
    FlowRow(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(headline.value, Modifier.alignByBaseline(), style = Serelina.type.figure)
        Text(headline.text, Modifier.alignByBaseline(), color = Serelina.colors.text2, style = Serelina.type.label)
    }
}

/** Le trait en pointillés s'explique une fois, sous le premier graphique qui en a un. */
internal fun List<TrendData>.firstWithAverage(): TrendKind? = find { it.kind in WithAverageLine && !it.isEmpty && it.hasAverage }?.kind

private val WithAverageLine = setOf(TrendKind.Sleep, TrendKind.Diapers, TrendKind.BottleVolumes, TrendKind.WakeWindows, TrendKind.TummyTime)
