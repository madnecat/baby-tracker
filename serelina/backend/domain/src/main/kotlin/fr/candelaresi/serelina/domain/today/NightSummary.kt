package fr.candelaresi.serelina.domain.today

import fr.candelaresi.serelina.domain.day.Night
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.sleep.SleepIntervals
import fr.candelaresi.serelina.domain.sleep.clippedBetween
import java.time.Duration
import java.time.Instant

/**
 * Le résumé d'une nuit (H1.1 « hier 19 h → 7 h · 9 h 10 de sommeil · 3 réveils · plus long : 4 h 05 · 5 repas ·
 * 2 couches · 1 médicament »), et « cette nuit » du mode nuit (H1.5 « 2 réveils · 5 h de sommeil »).
 *
 * Le sommeil vient des sommeils nettoyés (chevauchements fusionnés, minuteur oublié écarté, comme les totaux de
 * la 0.20), coupés aux bornes de la nuit. Un **réveil** : l'enfant se rendort après un éveil pendant la nuit,
 * soit le nombre de sommeils de la nuit moins un. Des faits, sans verdict.
 */
data class NightSummary(
    val night: Night,
    /** La fin retenue : celle de la nuit, ou maintenant pour « cette nuit ». */
    val until: Instant,
    val sleepMinutes: Long,
    val wakings: Int,
    val longestSleepMinutes: Long,
    val counts: EventCounts,
) {
    companion object {
        fun of(night: Night, until: Instant, events: List<Event>, sleeps: SleepIntervals): NightSummary {
            val clipped = sleeps.clippedBetween(night.from, until)
            val minutes = clipped.map { (from, to) -> Duration.between(from, to).toMillis() }
            return NightSummary(
                night = night,
                until = until,
                sleepMinutes = Math.round(minutes.sum() / 60_000.0),
                wakings = maxOf(0, clipped.size - 1),
                longestSleepMinutes = Math.round((minutes.maxOrNull() ?: 0L) / 60_000.0),
                counts = EventCounts.of(events, night.from, until),
            )
        }
    }
}
