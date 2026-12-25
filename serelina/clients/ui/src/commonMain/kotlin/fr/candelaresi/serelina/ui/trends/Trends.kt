package fr.candelaresi.serelina.ui.trends

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.SuggestionCard
import fr.candelaresi.serelina.contract.TrendChartResponse
import fr.candelaresi.serelina.contract.TrendsResponse
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** Les graphiques d'une période, comme les donne le serveur : l'app ne calcule rien, elle dessine. */
@Immutable
internal class Trends(response: TrendsResponse) {
    val receivedAt = Instant.parse(response.serverNow)

    /** Du plus ancien à aujourd'hui. */
    private val dates = response.dates.map(LocalDate::parse)
    val lastDay = dates.last()
    val charts = response.charts.mapNotNull { chart -> TrendKind.of(chart.chart)?.let { TrendData(it, dates, chart) } }
    val available = response.available.mapNotNull(TrendKind::of)
    val suggestion: SuggestionCard? = response.suggestion

    operator fun get(kind: TrendKind) = charts.find { it.kind == kind }
}

/** Un graphique : une valeur par jour de [dates], et ses chiffres. */
@Immutable
internal class TrendData(val kind: TrendKind, val dates: List<LocalDate>, private val response: TrendChartResponse) {
    /** `null` : avant la première saisie, ou rien à mesurer ce jour-là. */
    fun values(key: String): List<Long?> = response.series.find { it.key == key }?.values ?: List(dates.size) { null }

    /** Par jour, sur les jours finis. `null` : aucun ne l'est encore. */
    fun average(key: String): Double? = response.series.find { it.key == key }?.average

    /** Un jour est fini depuis la première saisie. */
    val hasAverage = response.series.any { it.average != null }

    fun figure(key: String): Double? = response.figures.find { it.key == key }?.value

    /** Rien de noté sur toute la période. */
    val isEmpty = response.points.isEmpty() && response.series.all { series -> series.values.all { it == null || it == 0L } }

    val points = response.points
    val doses = response.doses
}
