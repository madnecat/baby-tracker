package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.TrendChartResponse
import fr.candelaresi.serelina.contract.TrendFigureResponse
import fr.candelaresi.serelina.contract.TrendPointResponse
import fr.candelaresi.serelina.contract.TrendSeriesResponse
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.trends.TrendKind
import kotlin.random.Random
import kotlin.time.Duration.Companion.hours
import kotlinx.datetime.minus

/** Les graphiques d'exemple, un par sorte. */
internal class SampleTrendCharts(private val person: MePerson, private val clock: HouseholdClock) {
    /** Un nombre par jour autour de [usual] ; aujourd'hui n'est qu'à moitié passé. Les derniers jours sont les mêmes d'une période à l'autre. */
    private fun series(key: String, unit: String, count: Int, usual: Int, spread: Int): TrendSeriesResponse {
        val random = Random(key.hashCode() + person.id.hashCode())
        val values = List(count) { (usual + random.nextInt(-spread, spread + 1)).toLong() }.reversed().let { it.dropLast(1) + it.last() / 2 }
        return TrendSeriesResponse(key, unit, values, values.dropLast(1).average())
    }

    fun of(kind: TrendKind, count: Int): TrendChartResponse {
        fun days(key: String, unit: String, usual: Int, spread: Int) = series(key, unit, count, usual, spread)
        fun chart(series: List<TrendSeriesResponse>, vararg figures: Pair<String, Double?>) =
            TrendChartResponse(kind.code, series, figures.map { TrendFigureResponse(it.first, "", it.second) })
        return when (kind) {
            TrendKind.Sleep -> {
                val minutes = days("minutes", "minutes", 800, 60)
                val sleeps = days("count", "count", 6, 1)
                chart(listOf(minutes, sleeps), "averageMinutes" to minutes.average, "averageCount" to sleeps.average, "longestNightSleepMinutes" to 370.0)
            }
            TrendKind.NightAndNaps -> {
                val night = days("night", "minutes", 640, 40)
                val naps = days("naps", "minutes", 170, 50)
                chart(listOf(night, naps), "averageNightMinutes" to night.average, "averageNapMinutes" to naps.average, "longestNightSleepMinutes" to 370.0)
            }
            TrendKind.Feeds -> {
                val breast = days("breastfeeding", "count", 6, 1)
                val bottle = days("bottle", "count", 2, 1)
                chart(listOf(breast, bottle), "averagePerDay" to breast.average!! + bottle.average!!, "averageBreastfeeding" to breast.average, "averageBottle" to bottle.average)
            }
            TrendKind.Diapers -> {
                val diapers = days("count", "count", 6, 1)
                chart(listOf(diapers), "averagePerDay" to diapers.average, "averageWet" to diapers.average!! - 1, "averageDirty" to 2.5)
            }
            TrendKind.BottleVolumes -> {
                val ml = days("ml", "ml", 240, 60)
                val bottles = days("count", "count", 2, 1)
                chart(listOf(ml, bottles), "averageMlPerDay" to ml.average, "averageMlPerBottle" to 118.0, "averageCount" to bottles.average)
            }
            TrendKind.WakeWindows -> {
                val minutes = days("averageMinutes", "minutes", 85, 15)
                chart(listOf(minutes), "averageMinutes" to minutes.average, "shortestMinutes" to 35.0, "longestMinutes" to 150.0)
            }
            TrendKind.BreastSides -> chart(
                listOf(days("leftMinutes", "minutes", 54, 10), days("rightMinutes", "minutes", 46, 10)),
                "leftPercent" to 54.0, "rightPercent" to 46.0, "averageFeedMinutes" to 17.0, "feedsWithoutSides" to 3.0,
            )
            TrendKind.TummyTime -> {
                val minutes = days("minutes", "minutes", 18, 8)
                val sessions = days("count", "count", 3, 1)
                chart(listOf(minutes, sessions), "averageMinutes" to minutes.average, "averageCount" to sessions.average, "longestMinutes" to 14.0)
            }
            TrendKind.Temperature -> TrendChartResponse(
                kind.code,
                emptyList(),
                listOf("lastTenthsC" to 378.0, "highestTenthsC" to 391.0, "count" to 6.0).map { TrendFigureResponse(it.first, "", it.second) },
                points = listOf(40 to 376, 31 to 384, 26 to 391, 19 to 382, 9 to 386, 2 to 378).map { (ago, value) -> TrendPointResponse("${clock.now() - ago.hours}", value.toLong()) },
                doses = listOf(30, 18, 8).map { TrendPointResponse("${clock.now() - it.hours}", label = "Paracétamol") },
            )
            TrendKind.Growth -> TrendChartResponse(kind.code, emptyList(), emptyList())
        }
    }
}
