package fr.candelaresi.serelina.domain.journal

import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.day.CalendarDay
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.sleep.SleepIntervals
import fr.candelaresi.serelina.domain.sleep.clippedBetween
import fr.candelaresi.serelina.domain.today.EventCounts
import fr.candelaresi.serelina.domain.today.TimelineSegment
import fr.candelaresi.serelina.domain.today.timelineSegments
import fr.candelaresi.serelina.domain.trends.TrendFigure
import fr.candelaresi.serelina.domain.trends.TrendUnit
import java.time.Instant

/** Une frise du jour : un groupe et ses morceaux, coupés à minuit. */
data class JournalLane(val group: JournalGroup, val segments: List<TimelineSegment>)

/** Une ligne de la liste ; [duringOuting] : la sortie pendant laquelle elle a commencé (affichée en retrait, « ↳ »). */
data class JournalEntry(val event: Event, val duringOuting: EventId?)

/**
 * Le Journal d'un jour (H3.1, H3.2) : jour **calendaire** du fuseau du foyer (minuit → minuit, 23 ou 25 h un jour de
 * changement d'heure). Les frises des groupes activés (trois au plus, dans l'ordre sommeil, repas, couches, tummy
 * time), la bande des sorties, la liste de la plus récente à la plus ancienne (toutes les saisies qui touchent le
 * jour, une nuit commencée la veille comprise) et, avec un filtre, son résumé en chiffres (« 8 h 15 de sommeil
 * aujourd'hui · 4 sommeils »).
 */
data class JournalDay(
    val day: CalendarDay,
    val lanes: List<JournalLane>,
    val outings: List<TimelineSegment>?,
    val entries: List<JournalEntry>,
    val summary: List<TrendFigure>,
) {
    companion object {
        fun of(
            day: CalendarDay,
            events: List<Event>,
            sleeps: SleepIntervals,
            features: Collection<Feature>,
            filter: JournalGroup?,
            now: Instant,
        ): JournalDay {
            val touching = events.filter { it.startedAt < day.to && (it.endedAt ?: now) >= day.from }
            val segments = timelineSegments(touching, day.from, day.to, now)
            val lanes = JournalGroup.entries.filter { it.lane && it.availableWith(features) }.take(JournalGroup.MAX_LANES)
                .map { group -> JournalLane(group, segments.filter { it.type in group.types }) }
            val outingEvents = touching.filter { it.type == EventType.OUTING }
            val entries = touching.filter { filter == null || it.type in filter.types }
                .sortedByDescending { it.startedAt }
                .map { e -> JournalEntry(e, if (e.type == EventType.OUTING) null else outingAround(e, outingEvents, now)) }
            return JournalDay(
                day = day,
                lanes = lanes,
                outings = segments.filter { it.type == EventType.OUTING }.takeIf { JournalGroup.OUTINGS.availableWith(features) },
                entries = entries,
                summary = filter?.let { summary(it, day, touching, sleeps, now) }.orEmpty(),
            )
        }

        private fun outingAround(e: Event, outings: List<Event>, now: Instant): EventId? =
            outings.firstOrNull { o -> e.startedAt >= o.startedAt && e.startedAt < (o.endedAt ?: now) }?.id

        /** Le résumé d'un filtre : deux ou trois chiffres de la journée, sans verdict. */
        private fun summary(filter: JournalGroup, day: CalendarDay, events: List<Event>, sleeps: SleepIntervals, now: Instant): List<TrendFigure> {
            val counts = EventCounts.of(events, day.from, day.to)
            fun figure(key: String, unit: TrendUnit, value: Number) = TrendFigure(key, unit, value.toDouble())
            return when (filter) {
                JournalGroup.SLEEP -> {
                    val clipped = sleeps.clippedBetween(day.from, minOf(day.to, now))
                    val minutes = clipped.sumOf { (a, b) -> java.time.Duration.between(a, b).toMillis() } / 60_000.0
                    listOf(figure("sleepMinutes", TrendUnit.MINUTES, Math.round(minutes)), figure("sleepCount", TrendUnit.COUNT, clipped.size))
                }
                JournalGroup.FEEDS -> listOf(
                    figure("feeds", TrendUnit.COUNT, counts.feeds),
                    figure("breastfeeding", TrendUnit.COUNT, counts.breastfeeds),
                    figure("bottle", TrendUnit.COUNT, counts.bottles),
                )
                JournalGroup.DIAPERS -> listOf(
                    figure("diapers", TrendUnit.COUNT, counts.diapers),
                    figure("wet", TrendUnit.COUNT, counts.wetDiapers),
                    figure("dirty", TrendUnit.COUNT, counts.dirtyDiapers),
                )
                JournalGroup.MEDICATION -> listOf(
                    figure("medications", TrendUnit.COUNT, counts.medications),
                    figure("temperatures", TrendUnit.COUNT, counts.temperatures),
                )
                else -> listOf(figure("count", TrendUnit.COUNT, events.count { it.type in filter.types && it.startedAt >= day.from }))
            }
        }
    }
}
