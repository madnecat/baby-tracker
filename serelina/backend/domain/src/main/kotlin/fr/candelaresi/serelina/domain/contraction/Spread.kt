package fr.candelaresi.serelina.domain.contraction

import java.time.Duration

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

        /**
         * La moyenne, **tronquée** à la seconde, comme toutes les durées que l'API donne (`Duration.seconds`) :
         * ainsi la moyenne affichée reste toujours entre la plus courte et la plus longue affichées.
         */
        fun mean(values: List<Duration>): Duration =
            Duration.ofSeconds(values.sumOf { it.toMillis() } / (values.size * 1000L))
    }
}
