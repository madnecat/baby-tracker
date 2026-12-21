package fr.candelaresi.serelina.domain.journal

import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.day.CalendarDay
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.today.TimelineSegment
import fr.candelaresi.serelina.domain.today.timelineSegments
import fr.candelaresi.serelina.domain.trends.TrendDays
import fr.candelaresi.serelina.domain.trends.TrendInput
import fr.candelaresi.serelina.domain.trends.TrendSeries
import fr.candelaresi.serelina.domain.trends.TrendUnit
import fr.candelaresi.serelina.domain.sleep.clippedBetween
import fr.candelaresi.serelina.domain.sleep.minutesBetween
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** Des saisies instantanées de types voisins, réunies en une pastille (H3.3 : « un appui les détaille »). */
data class JournalDot(val at: Instant, val types: Set<EventType>, val eventIds: List<EventId>)

/** Une colonne de la semaine : les saisies qui durent (morceaux) et les pastilles. */
data class JournalColumn(val day: CalendarDay, val segments: List<TimelineSegment>, val dots: List<JournalDot>)

/** La semaine (H3.3) : du lundi au dimanche, les types choisis, et le résumé « sommeil / jour · repas / jour · couches / jour ». */
data class JournalWeek(val columns: List<JournalColumn>, val summary: List<TrendSeries>)

/** Le meilleur jour d'un mois pour une mesure : « plus longue nuit : 6 h 10, le 18 ». */
data class JournalRecord(val date: LocalDate, val minutes: Long)

/** Le mois (H3.4) : une valeur par jour de la mesure choisie, sa moyenne, celle du mois d'avant, la plus longue nuit. */
data class JournalMonth(val month: YearMonth, val measure: JournalGroup, val values: TrendSeries, val previousAverage: Double?, val longestNight: JournalRecord?)

/** Les vues « Semaine » et « Mois » du Journal, en jours **calendaires** du fuseau du foyer (le Journal suit le calendrier). */
object JournalPeriod {
    /** Deux saisies instantanées à moins de cet écart forment une seule pastille. */
    val DOT_GAP: Duration = Duration.ofMinutes(20)

    /** Les mesures du mois (H3.4 : « Sommeil · Repas · Couches »). */
    val MONTH_MEASURES = listOf(JournalGroup.SLEEP, JournalGroup.FEEDS, JournalGroup.DIAPERS)

    /** Le lundi de la semaine de [date]. */
    fun weekStart(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun week(input: TrendInput, groups: Set<JournalGroup>): JournalWeek {
        val types = groups.flatMap { it.types }.toSet()
        val columns = input.days.days.map { day ->
            val chosen = input.events.filter { it.type in types }
            val lasting = chosen.filter { it.type.isTimer }
            val instants = chosen.filter { !it.type.isTimer && it.startedAt >= day.from && it.startedAt < day.to }
            JournalColumn(day, timelineSegments(lasting, day.from, day.to, input.now).filter { it.from < it.to || it.running }, dots(instants))
        }
        return JournalWeek(columns, MONTH_MEASURES.map { measure(input, it) })
    }

    fun month(input: TrendInput, month: YearMonth, measure: JournalGroup, previous: TrendInput): JournalMonth =
        JournalMonth(
            month = month,
            measure = measure,
            values = measure(input, measure),
            previousAverage = measure(previous, measure).average,
            longestNight = if (measure == JournalGroup.SLEEP) longestNight(input) else null,
        )

    /** Une valeur par jour : minutes de sommeil (coupées à minuit), repas ou couches commencés ; vide pour un jour à venir. */
    fun measure(input: TrendInput, group: JournalGroup): TrendSeries = when (group) {
        JournalGroup.SLEEP -> input.days.series("sleepMinutes", TrendUnit.MINUTES) { day ->
            if (day.from >= input.now) null else input.sleeps.minutesBetween(day.from, input.end(day))
        }
        else -> input.days.series(group.code, TrendUnit.COUNT) { day ->
            if (day.from >= input.now) null else input.startedOn(day).count { it.type in group.types }.toLong()
        }
    }

    /** La plus longue nuit du mois : le plus long sommeil d'une plage de nuit, rangé au matin où la nuit finit. */
    private fun longestNight(input: TrendInput): JournalRecord? = input.days.days.mapNotNull { day ->
        val night = input.nightRange.nightEndingOn(day.date)
        if (night.from >= input.now) return@mapNotNull null
        input.sleeps.clippedBetween(night.from, minOf(night.to, input.now))
            .maxOfOrNull { (a, b) -> Duration.between(a, b).toMinutes() }
            ?.let { JournalRecord(day.date, it) }
    }.maxByOrNull { it.minutes }

    private fun dots(instants: List<Event>): List<JournalDot> {
        val groups = mutableListOf<MutableList<Event>>()
        for (e in instants.sortedBy { it.startedAt }) {
            val current = groups.lastOrNull()
            if (current != null && Duration.between(current.first().startedAt, e.startedAt) < DOT_GAP) current += e else groups += mutableListOf(e)
        }
        return groups.map { g -> JournalDot(g.first().startedAt, g.map { it.type }.toSet(), g.map { it.id }) }
    }

}
