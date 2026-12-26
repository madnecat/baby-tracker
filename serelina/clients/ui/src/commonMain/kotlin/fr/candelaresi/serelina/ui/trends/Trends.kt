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

    /** Les jours d'avant la toute première saisie, qui n'ont rien à montrer. Il reste au moins une semaine : une barre seule ne dit rien. */
    private val skipped = response.dates.indices
        .firstOrNull { day -> response.charts.any { chart -> chart.series.any { it.values.getOrNull(day) != null } } }
        ?.coerceAtMost((response.dates.size - DAYS_AT_LEAST).coerceAtLeast(0)) ?: 0

    /** Du plus ancien à aujourd'hui. */
    private val dates = response.dates.drop(skipped).map(LocalDate::parse)
    val lastDay = dates.last()
    val charts = response.charts.mapNotNull { chart -> TrendKind.of(chart.chart)?.let { TrendData(it, dates, chart, skipped) } }
    val available = response.available.mapNotNull(TrendKind::of)
    val suggestion: SuggestionCard? = response.suggestion

    operator fun get(kind: TrendKind) = charts.find { it.kind == kind }

    private companion object {
        const val DAYS_AT_LEAST = 7
    }
}

/** Un graphique : une valeur par jour de [dates], et ses chiffres. [skipped] : les jours de [response] d'avant [dates]. */
@Immutable
internal class TrendData(val kind: TrendKind, val dates: List<LocalDate>, private val response: TrendChartResponse, private val skipped: Int = 0) {
    /** `null` : avant la première saisie, ou rien à mesurer ce jour-là. */
    fun values(key: String): List<Long?> = response.series.find { it.key == key }?.values?.drop(skipped) ?: List(dates.size) { null }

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
