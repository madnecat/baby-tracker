package fr.candelaresi.serelina.ui.trends

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.trend_legend_bottle
import fr.candelaresi.serelina.ui.resources.trend_legend_breast
import fr.candelaresi.serelina.ui.resources.trend_legend_dose
import fr.candelaresi.serelina.ui.resources.trend_legend_left
import fr.candelaresi.serelina.ui.resources.trend_legend_naps
import fr.candelaresi.serelina.ui.resources.trend_legend_night
import fr.candelaresi.serelina.ui.resources.trend_legend_night_range
import fr.candelaresi.serelina.ui.resources.trend_legend_right
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.NightRange
import fr.candelaresi.serelina.ui.time.spokenTime
import fr.candelaresi.serelina.ui.trends.chart.BarChart
import fr.candelaresi.serelina.ui.trends.chart.BarLayer
import fr.candelaresi.serelina.ui.trends.chart.BarScale
import fr.candelaresi.serelina.ui.trends.chart.LegendMark
import org.jetbrains.compose.resources.stringResource

/** Les barres d'un graphique ; `null` : il se dessine autrement ([TrendKind.Temperature], [TrendKind.Growth]). */
@Composable
internal fun barsOf(data: TrendData): BarChart? {
    val colors = Serelina.colors.data
    fun one(key: String, color: Color, scale: BarScale, outlined: Boolean = false) = BarChart(listOf(BarLayer(data.values(key), color, outlined)), data.average(key), scale)
    return when (data.kind) {
        TrendKind.Sleep -> one("minutes", colors.sleep, BarScale.Minutes)
        // Deux grandeurs l'une sur l'autre : pas de trait de moyenne, il ne dirait pas laquelle.
        TrendKind.NightAndNaps -> BarChart(
            listOf(BarLayer(data.values("night"), colors.sleep), BarLayer(data.values("naps"), colors.sleep, outlined = true)),
            average = null,
            BarScale.Minutes,
        )
        TrendKind.Feeds -> BarChart(
            listOf(BarLayer(data.values("breastfeeding"), colors.feeding), BarLayer(data.values("bottle"), colors.bottle)),
            average = null,
            BarScale.Counts,
        )
        TrendKind.Diapers -> one("count", colors.diaper, BarScale.Counts)
        TrendKind.BottleVolumes -> one("ml", colors.bottle, BarScale.Millilitres)
        // En contour : l'éveil est l'envers du sommeil.
        TrendKind.WakeWindows -> one("averageMinutes", colors.other, BarScale.Minutes, outlined = true)
        TrendKind.TummyTime -> one("minutes", colors.other, BarScale.Minutes)
        TrendKind.BreastSides -> BarChart(
            listOf(BarLayer(data.values("leftMinutes"), colors.feeding), BarLayer(data.values("rightMinutes"), colors.feeding, outlined = true)),
            average = null,
            BarScale.Minutes,
        )
        TrendKind.Temperature, TrendKind.Growth -> null
    }
}

/** Le nom des couleurs, pour un graphique qui en a plusieurs. [night] : la plage de nuit du foyer, si elle est connue. */
@Composable
internal fun legendOf(data: TrendData, night: NightRange?): List<LegendMark> {
    val colors = Serelina.colors.data
    return when (data.kind) {
        TrendKind.NightAndNaps -> listOf(
            LegendMark(
                if (night == null) stringResource(Res.string.trend_legend_night)
                else stringResource(Res.string.trend_legend_night_range, spokenTime(night.start), spokenTime(night.end)),
                colors.sleep,
            ),
            LegendMark(stringResource(Res.string.trend_legend_naps), colors.sleep, outlined = true),
        )
        TrendKind.Feeds -> listOf(
            LegendMark(stringResource(Res.string.trend_legend_breast), colors.feeding),
            LegendMark(stringResource(Res.string.trend_legend_bottle), colors.bottle),
        )
        TrendKind.BreastSides -> listOf(
            LegendMark(stringResource(Res.string.trend_legend_left), colors.feeding),
            LegendMark(stringResource(Res.string.trend_legend_right), colors.feeding, outlined = true),
        )
        TrendKind.Temperature -> listOfNotNull(LegendMark(stringResource(Res.string.trend_legend_dose), colors.other, diamond = true).takeIf { data.doses.isNotEmpty() })
        else -> emptyList()
    }
}
