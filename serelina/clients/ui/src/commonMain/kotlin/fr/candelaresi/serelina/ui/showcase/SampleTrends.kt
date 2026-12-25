package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.SuggestionCard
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalTime
import kotlinx.datetime.minus

private val Usual = listOf(TrendKind.Sleep, TrendKind.NightAndNaps, TrendKind.Feeds, TrendKind.Diapers, TrendKind.BreastSides, TrendKind.Growth)

/** Les Tendances de la page de démonstration : des chiffres tirés au sort, toujours les mêmes, et « Personnaliser » qui marche. */
internal class SampleTrends(private val person: MePerson, private val clock: HouseholdClock) : TrendsReader {
    private val charts = SampleTrendCharts(person, clock)
    private val available = TrendKind.entries.filter { it.existsFor(person) }
    private var shown by mutableStateOf(Usual.filter { it in available }.ifEmpty { available })
    private var suggested = TrendKind.NightAndNaps !in available && TrendKind.Sleep in available
    private val answers = mutableMapOf<Pair<TrendPeriod, TrendKind?>, MutableStateFlow<Resource<TrendsResponse>>>()

    val session = TrendsSession(
        person,
        this,
        Choice(),
        Suggestion(),
        SampleGrowth(person, clock).session,
        NightRange(LocalTime(19, 0), LocalTime(7, 0), clock.timeZone),
        Side.Right,
        severalChildren = true,
    )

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
            (kind?.let(::listOf) ?: shown).map { charts.of(it, count) },
            available.map { it.code },
            SuggestionCard("night_and_naps", "19:00", "07:00").takeIf { suggested },
        )
    }
}
