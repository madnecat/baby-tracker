package fr.candelaresi.serelina.domain.contraction

import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.event.Intensity
import java.time.Duration
import java.time.Instant

/**
 * Une contraction (B-111) : une saisie `contraction` (B-107) vue par les séries. On la crée, l'arrête, la
 * corrige et la supprime par les routes des saisies ; ici, seulement ce que les séries en lisent.
 * [endedAt] vide : contraction en cours (minuteur).
 */
data class Contraction(
    val id: EventId,
    val startedAt: Instant,
    val endedAt: Instant?,
    val intensity: Intensity?,
) {
    val isRunning: Boolean get() = endedAt == null

    /** Sa durée ; `null` tant qu'elle est en cours. */
    val duration: Duration? get() = endedAt?.let { Duration.between(startedAt, it) }
}

/** Une contraction dans sa série, avec l'écart depuis le **début** de la précédente (début à début, comme la 0.20). */
data class SeriesEntry(val contraction: Contraction, val gapFromPrevious: Duration?)

/**
 * Des durées (écarts ou durées de contraction) résumées : la première et la dernière (« écart 11 → 5 min »,
 * H8.5, H8.6), la plus courte et la plus longue (« écart 8 à 20 min », H8.6), la moyenne (H8.4). Des faits,
 * jamais un verdict : aucun seuil ici (design/decisions.md, C1).
 */
data class Spread(val first: Duration, val last: Duration, val min: Duration, val max: Duration, val mean: Duration) {
    companion object {
        /** `null` s'il n'y a aucune valeur. */
        fun of(values: List<Duration>): Spread? {
            if (values.isEmpty()) return null
            return Spread(values.first(), values.last(), values.min(), values.max(), mean(values))
        }

        /** La moyenne, arrondie à la seconde. */
        fun mean(values: List<Duration>): Duration {
            val millis = values.sumOf { it.toMillis() } / values.size
            return Duration.ofSeconds(Math.round(millis / 1000.0))
        }
    }
}
