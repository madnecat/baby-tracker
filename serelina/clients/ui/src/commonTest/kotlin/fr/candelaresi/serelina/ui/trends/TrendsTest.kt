package fr.candelaresi.serelina.ui.trends

import fr.candelaresi.serelina.contract.TrendChartResponse
import fr.candelaresi.serelina.contract.TrendSeriesResponse
import fr.candelaresi.serelina.contract.TrendsResponse
import fr.candelaresi.serelina.ui.trends.chart.labelledDays
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

class TrendsTest {
    private val today = LocalDate(2026, 12, 26)

    /** [known] : le nombre de jours depuis la première saisie. */
    private fun trends(days: Int, known: Int) = Trends(
        TrendsResponse(
            "2026-12-26T06:00:00Z",
            "3m",
            List(days) { "${today.minus(days - 1 - it, DateTimeUnit.DAY)}" },
            listOf(TrendChartResponse("diapers", listOf(TrendSeriesResponse("count", "count", List(days) { if (it < days - known) null else it.toLong() }, null)), emptyList())),
            emptyList(),
            null,
        ),
    )[TrendKind.Diapers]!!

    @Test
    fun les_jours_d_avant_la_premiere_saisie_ne_sont_pas_dessines() {
        val data = trends(92, 52)
        assertEquals(LocalDate(2026, 11, 5), data.dates.first())
        assertEquals(today, data.dates.last())
        assertEquals(List(52) { 40L + it }, data.values("count"))
        assertEquals(listOf(LocalDate(2026, 11, 5), LocalDate(2026, 12, 1), today), labelledDays(data.dates).map { data.dates[it] })
    }

    @Test
    fun il_reste_au_moins_une_semaine() {
        assertEquals(7, trends(30, 2).dates.size)
        assertEquals(listOf(null, null, null, null, null, 28L, 29L), trends(30, 2).values("count"))
        assertEquals(30, trends(30, 0).dates.size)
    }
}
