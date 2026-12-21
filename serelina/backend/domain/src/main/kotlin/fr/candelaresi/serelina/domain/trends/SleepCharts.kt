package fr.candelaresi.serelina.domain.trends

import fr.candelaresi.serelina.domain.day.CalendarDay
import fr.candelaresi.serelina.domain.sleep.clippedBetween
import fr.candelaresi.serelina.domain.sleep.instant
import fr.candelaresi.serelina.domain.sleep.kept
import fr.candelaresi.serelina.domain.sleep.minutesBetween
import java.time.Instant

/**
 * Les graphiques du sommeil. Le sommeil d'un jour est coupé à minuit (un nouveau-né passe minuit presque chaque
 * nuit), sur les sommeils nettoyés comme la 0.20 (`sleepStats`) ; un sommeil compte pour le jour où il commence.
 */
internal object SleepCharts {
    /** « Sommeil par jour » (H4.1, H4.4) : minutes et nombre de sommeils ; moyenne, sommeils par jour, plus long. */
    fun sleep(input: TrendInput): TrendChartData {
        val days = input.days
        val total = days.series("minutes", TrendUnit.MINUTES) { input.sleeps.minutesBetween(it.from, input.end(it)) }
        val count = days.series("count", TrendUnit.COUNT) { day -> startedOn(input, day).size.toLong() }
        val longest = input.sleeps.kept().filter { (start, _) -> start >= days.days.first().from }.maxOfOrNull { (a, b) -> minutes(a, b) }
        return TrendChartData(
            TrendChart.SLEEP,
            listOf(total, count),
            listOf(
                TrendFigure("averageMinutes", TrendUnit.MINUTES, total.average),
                TrendFigure("averageCount", TrendUnit.COUNT, count.average),
                TrendFigure("longestMinutes", TrendUnit.MINUTES, longest?.toDouble()),
            ),
        )
    }

    /**
     * « Nuit et siestes » (H4.3, selon la plage de nuit du foyer) : la nuit appartient au matin où elle finit (api.md) ;
     * les siestes d'un jour, son sommeil hors des plages de nuit. Chiffres : nuit moyenne, siestes moyennes, plus
     * long sommeil d'une nuit.
     */
    fun nightAndNaps(input: TrendInput): TrendChartData {
        val days = input.days
        val nights = days.days.associateWith { input.nightRange.nightEndingOn(it.date) }
        val night = days.series("night", TrendUnit.MINUTES) { day ->
            val n = nights.getValue(day)
            if (n.from >= input.now) null else input.sleeps.minutesBetween(n.from, minOf(n.to, input.now))
        }
        val naps = days.series("naps", TrendUnit.MINUTES) { day -> napMinutes(input, day) }
        val longest = days.days.flatMap { day ->
            val n = nights.getValue(day)
            input.sleeps.clippedBetween(n.from, minOf(n.to, input.now)).map { (a, b) -> minutes(a, b) }
        }.maxOrNull()
        return TrendChartData(
            TrendChart.NIGHT_AND_NAPS,
            listOf(night, naps),
            listOf(
                TrendFigure("averageNightMinutes", TrendUnit.MINUTES, night.average),
                TrendFigure("averageNapMinutes", TrendUnit.MINUTES, naps.average),
                TrendFigure("longestNightSleepMinutes", TrendUnit.MINUTES, longest?.toDouble()),
            ),
        )
    }

    /** Le sommeil du jour en dehors des plages de nuit qui le touchent (celle du matin et celle du soir). */
    private fun napMinutes(input: TrendInput, day: CalendarDay): Long {
        val end = input.end(day)
        if (end <= day.from) return 0
        val nights = listOf(input.nightRange.nightEndingOn(day.date), input.nightRange.nightEndingOn(day.date.plusDays(1)))
        val inNights = nights.sumOf { n ->
            val from = maxOf(n.from, day.from)
            val to = minOf(n.to, end)
            if (from < to) input.sleeps.minutesBetween(from, to) else 0L
        }
        return maxOf(0, input.sleeps.minutesBetween(day.from, end) - inNights)
    }

    /** « Fenêtres d'éveil » : l'éveil moyen de chaque jour (rangé au jour du réveil) ; moyenne, plus court, plus long. */
    fun wakeWindows(input: TrendInput): TrendChartData {
        val kept = input.wakeWindows.filter { !it.excluded }
        fun on(day: CalendarDay) = kept.filter { it.wokeAt.instant() >= day.from && it.wokeAt.instant() < day.to }
        val average = input.days.series("averageMinutes", TrendUnit.MINUTES) { day ->
            on(day).takeIf { it.isNotEmpty() }?.let { w -> Math.round(w.map { it.minutes }.average()) }
        }
        val inPeriod = input.days.countedDays().flatMap(::on).map { it.minutes }
        return TrendChartData(
            TrendChart.WAKE_WINDOWS,
            listOf(average),
            listOf(
                TrendFigure("averageMinutes", TrendUnit.MINUTES, inPeriod.takeIf { it.isNotEmpty() }?.average()),
                TrendFigure("shortestMinutes", TrendUnit.MINUTES, inPeriod.minOrNull()?.let { Math.round(it).toDouble() }),
                TrendFigure("longestMinutes", TrendUnit.MINUTES, inPeriod.maxOrNull()?.let { Math.round(it).toDouble() }),
            ),
        )
    }

    private fun startedOn(input: TrendInput, day: CalendarDay): List<Pair<Instant, Instant>> =
        input.sleeps.kept().filter { (start, _) -> start >= day.from && start < day.to }
}
