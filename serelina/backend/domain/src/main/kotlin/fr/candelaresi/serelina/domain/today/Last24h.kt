package fr.candelaresi.serelina.domain.today

import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.sleep.SleepIntervals
import fr.candelaresi.serelina.domain.sleep.minutesBetween
import java.time.Duration
import java.time.Instant

/** Un morceau de frise : une saisie coupée aux bornes de la frise ([from] = [to] pour une saisie instantanée). */
data class TimelineSegment(val eventId: EventId, val type: EventType, val from: Instant, val to: Instant, val running: Boolean)

/** Coupe les saisies à `[from, to]` pour une frise (Aujourd'hui, Journal) ; un minuteur en cours va jusqu'à [now]. */
fun timelineSegments(events: List<Event>, from: Instant, to: Instant, now: Instant): List<TimelineSegment> =
    events.mapNotNull { e ->
        val end = e.endedAt ?: maxOf(now, e.startedAt)
        if (e.startedAt > to || end < from) return@mapNotNull null
        TimelineSegment(e.id, e.type, maxOf(e.startedAt, from), minOf(end, to), e.isRunning)
    }.sortedBy { it.from }

/**
 * La carte « Dernières 24 h » (H1.2, H1.14) : la frise glissante qui finit maintenant, ses compteurs (repas, couches,
 * sommeil total, médicaments, températures) et les dernières saisies (deux pour un enfant, trois pour une fiche
 * adulte, comme les maquettes), de la plus récente à la plus ancienne.
 */
data class Last24h(
    val from: Instant,
    val segments: List<TimelineSegment>,
    val counts: EventCounts,
    val sleepMinutes: Long,
    val latest: List<Event>,
) {
    companion object {
        val LENGTH: Duration = Duration.ofHours(24)

        fun of(events: List<Event>, sleeps: SleepIntervals, now: Instant, latestCount: Int): Last24h {
            val from = now.minus(LENGTH)
            return Last24h(
                from = from,
                segments = timelineSegments(events, from, now, now),
                counts = EventCounts.of(events, from, now.plusSeconds(1)),
                sleepMinutes = sleeps.minutesBetween(from, now),
                latest = events.filter { it.startedAt in from..now }.sortedByDescending { it.startedAt }.take(latestCount),
            )
        }
    }
}
