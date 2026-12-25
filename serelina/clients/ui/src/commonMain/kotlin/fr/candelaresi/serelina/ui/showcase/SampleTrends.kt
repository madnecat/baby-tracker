package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.SuggestionCard
import fr.candelaresi.serelina.contract.TrendChartResponse
import fr.candelaresi.serelina.contract.TrendFigureResponse
import fr.candelaresi.serelina.contract.TrendPointResponse
import fr.candelaresi.serelina.contract.TrendSeriesResponse
import fr.candelaresi.serelina.contract.TrendsResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.time.NightRange
import fr.candelaresi.serelina.ui.trends.ChartChoice
import fr.candelaresi.serelina.ui.trends.SuggestionAnswer
import fr.candelaresi.serelina.ui.trends.TrendKind
import fr.candelaresi.serelina.ui.trends.TrendPeriod
import fr.candelaresi.serelina.ui.trends.TrendsReader
import fr.candelaresi.serelina.ui.trends.TrendsSession
import kotlin.random.Random
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus

/** Les Tendances de la page de démonstration : des chiffres tirés au sort, toujours les mêmes, et « Personnaliser » qui marche. */
internal class SampleTrends(private val person: MePerson, private val clock: HouseholdClock) : TrendsReader {
    private val available = TrendKind.entries.filter { it.existsFor(person) }
    private var shown by mutableStateOf(listOf(TrendKind.Sleep, TrendKind.NightAndNaps, TrendKind.Feeds, TrendKind.Diapers, TrendKind.BreastSides, TrendKind.Growth).filter { it in available }.ifEmpty { available })
    private var suggested = TrendKind.NightAndNaps !in available && TrendKind.Sleep in available
    private val answers = mutableMapOf<Pair<TrendPeriod, TrendKind?>, MutableStateFlow<Resource<TrendsResponse>>>()

    val session = TrendsSession(person, this, Choice(), Suggestion(), SampleGrowth(person, clock).session, NightRange(LocalTime(19, 0), LocalTime(7, 0), clock.timeZone), Side.Right)

    override fun trends(period: TrendPeriod, kind: TrendKind?) = answers.getOrPut(period to kind) { MutableStateFlow(Resource(compute(period, kind))) }

    override fun retry() = Unit

    private fun changed() = answers.forEach { (query, answer) -> answer.value = Resource(compute(query.first, query.second)) }

    private inner class Choice : ChartChoice {
        override val pending: List<TrendKind>? = null
        override val problem: ApiProblem? = null

        override fun show(kinds: List<TrendKind>) {
            shown = kinds
            changed()
        }

        override fun retry() = Unit
    }

    private inner class Suggestion : SuggestionAnswer {
        override val answering: Boolean? = null
        override val problem: ApiProblem? = null

        override fun answer(accept: Boolean) {
            suggested = false
            changed()
        }
    }

    private fun compute(period: TrendPeriod, kind: TrendKind?): TrendsResponse {
        val count = when (period) {
            TrendPeriod.Week -> 7
            TrendPeriod.Month -> 30
            TrendPeriod.Quarter -> 92
        }
        val today = clock.today()
        return TrendsResponse(
            "${clock.now()}",
            period.code,
            List(count) { "${today.minus(count - 1 - it, DateTimeUnit.DAY)}" },
            (kind?.let(::listOf) ?: shown).map { chart(it, count) },
            available.map { it.code },
            SuggestionCard("night_and_naps", "19:00", "07:00").takeIf { suggested },
        )
    }

    /** Un nombre par jour autour de [usual] ; aujourd'hui n'est qu'à moitié passé. Les derniers jours sont les mêmes d'une période à l'autre. */
    private fun series(key: String, unit: String, count: Int, usual: Int, spread: Int): TrendSeriesResponse {
        val random = Random(key.hashCode() + person.id.hashCode())
        val values = List(count) { (usual + random.nextInt(-spread, spread + 1)).toLong() }.reversed().let { it.dropLast(1) + it.last() / 2 }
        return TrendSeriesResponse(key, unit, values, values.dropLast(1).average())
    }

    private fun chart(kind: TrendKind, count: Int): TrendChartResponse {
        fun days(key: String, unit: String, usual: Int, spread: Int) = series(key, unit, count, usual, spread)
        fun chart(series: List<TrendSeriesResponse>, vararg figures: Pair<String, Double?>) = TrendChartResponse(kind.code, series, figures.map { TrendFigureResponse(it.first, "", it.second) })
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
            TrendKind.Diapers -> days("count", "count", 6, 1).let { chart(listOf(it), "averagePerDay" to it.average, "averageWet" to it.average!! - 1, "averageDirty" to 2.5) }
            TrendKind.BottleVolumes -> {
                val ml = days("ml", "ml", 240, 60)
                val bottles = days("count", "count", 2, 1)
                chart(listOf(ml, bottles), "averageMlPerDay" to ml.average, "averageMlPerBottle" to 118.0, "averageCount" to bottles.average)
            }
            TrendKind.WakeWindows -> days("averageMinutes", "minutes", 85, 15).let { chart(listOf(it), "averageMinutes" to it.average, "shortestMinutes" to 35.0, "longestMinutes" to 150.0) }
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
