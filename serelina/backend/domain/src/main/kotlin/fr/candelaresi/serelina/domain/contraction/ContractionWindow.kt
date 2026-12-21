package fr.candelaresi.serelina.domain.contraction

import java.time.Duration
import java.time.Instant

/**
 * Les contractions commencées dans une fenêtre qui finit maintenant : la carte « Dernière heure » (H8.1) et les
 * onglets « 1 h » et « 2 h » de la vue contractions (H8.4). [meanGap] : la moyenne des écarts début à début entre
 * deux contractions de la fenêtre (`null` s'il y en a moins de deux) ; [meanDuration] : celle des contractions
 * finies (`null` s'il n'y en a pas). La fenêtre ne tient pas compte des séries : c'est l'heure qui compte.
 */
data class ContractionWindow(val length: Duration, val count: Int, val meanGap: Duration?, val meanDuration: Duration?) {
    companion object {
        /** La carte « Dernière heure ». */
        val LAST_HOUR: Duration = Duration.ofHours(1)

        /** L'onglet « 2 h » de H8.4. */
        val LAST_TWO_HOURS: Duration = Duration.ofHours(2)

        /** Les contractions commencées après `now − length` (exclu) et au plus tard à [now]. */
        fun of(contractions: List<Contraction>, now: Instant, length: Duration): ContractionWindow {
            val from = now.minus(length)
            val inside = contractions.filter { it.startedAt > from && it.startedAt <= now }.sortedBy { it.startedAt }
            val gaps = inside.zipWithNext { a, b -> Duration.between(a.startedAt, b.startedAt) }
            val durations = inside.mapNotNull { it.duration }
            return ContractionWindow(
                length = length,
                count = inside.size,
                meanGap = gaps.takeIf { it.isNotEmpty() }?.let(Spread::mean),
                meanDuration = durations.takeIf { it.isNotEmpty() }?.let(Spread::mean),
            )
        }
    }
}
