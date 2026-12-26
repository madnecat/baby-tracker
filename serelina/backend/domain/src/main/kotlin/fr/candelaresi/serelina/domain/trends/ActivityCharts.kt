package fr.candelaresi.serelina.domain.trends

import fr.candelaresi.serelina.domain.day.CalendarDay
import fr.candelaresi.serelina.domain.event.BottleDetails
import fr.candelaresi.serelina.domain.event.BreastfeedingDetails
import fr.candelaresi.serelina.domain.event.DiaperDetails
import fr.candelaresi.serelina.domain.event.EventType

/** Les graphiques des repas, couches et du temps sur le ventre : des comptes et des sommes par jour, sans norme. */
internal object ActivityCharts {
    /** « Repas par jour » (H4.1) : tétées et biberons empilés, jamais mélangés. */
    fun feeds(input: TrendInput): TrendChartData {
        val breast = input.days.series("breastfeeding", TrendUnit.COUNT) { count(input, it, EventType.BREASTFEEDING) }
        val bottle = input.days.series("bottle", TrendUnit.COUNT) { count(input, it, EventType.BOTTLE) }
        val total = input.days.average(breast.values.zip(bottle.values) { a, b -> (a ?: 0) + (b ?: 0) })
        return TrendChartData(
            TrendChart.FEEDS,
            listOf(breast, bottle),
            listOf(
                TrendFigure("averagePerDay", TrendUnit.COUNT, total),
                TrendFigure("averageBreastfeeding", TrendUnit.COUNT, breast.average),
                TrendFigure("averageBottle", TrendUnit.COUNT, bottle.average),
            ),
        )
    }

    /** « Couches par jour » : toutes, mouillées, sales (une couche peut être les deux). */
    fun diapers(input: TrendInput): TrendChartData {
        fun diapers(day: CalendarDay) = input.startedOn(day).mapNotNull { it.details as? DiaperDetails }
        val total = input.days.series("count", TrendUnit.COUNT) { diapers(it).size.toLong() }
        val wet = input.days.series("wet", TrendUnit.COUNT) { day -> diapers(day).count { it.wet }.toLong() }
        val dirty = input.days.series("dirty", TrendUnit.COUNT) { day -> diapers(day).count { it.dirty }.toLong() }
        return TrendChartData(
            TrendChart.DIAPERS,
            listOf(total, wet, dirty),
            listOf(
                TrendFigure("averagePerDay", TrendUnit.COUNT, total.average),
                TrendFigure("averageWet", TrendUnit.COUNT, wet.average),
                TrendFigure("averageDirty", TrendUnit.COUNT, dirty.average),
            ),
        )
    }

    /** « Volumes de biberon » : millilitres et biberons par jour ; volume moyen d'un biberon sur les jours comptés. */
    fun bottleVolumes(input: TrendInput): TrendChartData {
        fun bottles(day: CalendarDay) = input.startedOn(day).mapNotNull { it.details as? BottleDetails }
        val ml = input.days.series("ml", TrendUnit.MILLILITRES) { day -> bottles(day).sumOf { it.volumeMl }.toLong() }
        val count = input.days.series("count", TrendUnit.COUNT) { bottles(it).size.toLong() }
        val all = input.days.countedDays().flatMap(::bottles)
        return TrendChartData(
            TrendChart.BOTTLE_VOLUMES,
            listOf(ml, count),
            listOf(
                TrendFigure("averageMlPerDay", TrendUnit.MILLILITRES, ml.average),
                TrendFigure("averageMlPerBottle", TrendUnit.MILLILITRES, all.takeIf { it.isNotEmpty() }?.map { it.volumeMl }?.average()),
                TrendFigure("averageCount", TrendUnit.COUNT, count.average),
            ),
        )
    }

    /** « Côtés de tétée » : minutes à gauche et à droite par jour ; part de chaque côté, durée moyenne d'une tétée, et combien n'ont pas de répartition. */
    fun breastSides(input: TrendInput): TrendChartData {
        fun breastfeeds(day: CalendarDay) = input.startedOn(day).mapNotNull { it.details as? BreastfeedingDetails }
        fun feeds(day: CalendarDay) = breastfeeds(day).mapNotNull { it.sides }
        val left = input.days.series("leftMinutes", TrendUnit.MINUTES) { day -> Math.round(feeds(day).sumOf { it.leftSeconds } / 60.0) }
        val right = input.days.series("rightMinutes", TrendUnit.MINUTES) { day -> Math.round(feeds(day).sumOf { it.rightSeconds } / 60.0) }
        val all = input.days.countedDays().flatMap(::feeds)
        val total = all.sumOf { it.totalSeconds }
        return TrendChartData(
            TrendChart.BREAST_SIDES,
            listOf(left, right),
            listOf(
                TrendFigure("leftPercent", TrendUnit.PERCENT, if (total > 0) 100.0 * all.sumOf { it.leftSeconds } / total else null),
                TrendFigure("rightPercent", TrendUnit.PERCENT, if (total > 0) 100.0 * all.sumOf { it.rightSeconds } / total else null),
                TrendFigure("averageFeedMinutes", TrendUnit.MINUTES, all.takeIf { it.isNotEmpty() }?.map { it.totalSeconds / 60.0 }?.average()),
                TrendFigure("feedsWithoutSides", TrendUnit.COUNT, input.days.countedDays().flatMap(::breastfeeds).count { it.sides == null }.toDouble()),
            ),
        )
    }

    /** « Tummy time » : minutes et séances par jour ; moyenne, séances par jour, plus longue séance. */
    fun tummyTime(input: TrendInput): TrendChartData {
        val sessions = input.events.filter { it.type == EventType.TUMMY_TIME }
        val minutesPerDay = input.days.series("minutes", TrendUnit.MINUTES) { day ->
            sessions.sumOf { s ->
                val from = maxOf(s.startedAt, day.from)
                val to = minOf(s.endedAt ?: input.now, input.end(day))
                if (from < to) minutes(from, to) else 0L
            }
        }
        val count = input.days.series("count", TrendUnit.COUNT) { count(input, it, EventType.TUMMY_TIME) }
        val first = input.days.days.first().from
        val longest = sessions.filter { it.startedAt >= first }.maxOfOrNull { minutes(it.startedAt, it.endedAt ?: input.now) }
        return TrendChartData(
            TrendChart.TUMMY_TIME,
            listOf(minutesPerDay, count),
            listOf(
                TrendFigure("averageMinutes", TrendUnit.MINUTES, minutesPerDay.average),
                TrendFigure("averageCount", TrendUnit.COUNT, count.average),
                TrendFigure("longestMinutes", TrendUnit.MINUTES, longest?.toDouble()),
            ),
        )
    }

    private fun count(input: TrendInput, day: CalendarDay, type: EventType): Long = input.startedOn(day).count { it.type == type }.toLong()
}
