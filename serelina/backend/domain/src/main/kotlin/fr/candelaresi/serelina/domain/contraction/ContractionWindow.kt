package fr.candelaresi.serelina.domain.contraction

import java.time.Duration
import java.time.Instant

/**
 * Les contractions de la série la plus récente commencées dans une fenêtre qui finit maintenant : la carte
 * « Dernière heure » (H8.1) et les onglets « 1 h » et « 2 h » de la vue contractions (H8.4). [meanGap] : la moyenne
 * des écarts début à début entre deux contractions de la fenêtre (`null` s'il y en a moins de deux) ;
 * [meanDuration] : celle des contractions finies (`null` s'il n'y en a pas).
 *
 * Seulement la série la plus récente : une fenêtre de 2 h peut toucher la fin d'une série précédente, et l'heure
 * de calme qui les sépare fausserait l'écart moyen ; les blocs dessinés (la série ouverte) et les chiffres
 * restent ainsi d'accord. Une heure tient toujours dans une seule série. Écart voulu avec la 0.20, qui comptait
 * toutes les contractions qui touchaient la fenêtre ; ici, celles qui y ont **commencé** (une contraction notée
 * jusqu'à 5 min en avance, horloge d'un téléphone, compte aussi).
 */
data class ContractionWindow(val length: Duration, val count: Int, val meanGap: Duration?, val meanDuration: Duration?) {
    companion object {
        /** La carte « Dernière heure ». */
        val LAST_HOUR: Duration = Duration.ofHours(1)

        /** L'onglet « 2 h » de H8.4. */
        val LAST_TWO_HOURS: Duration = Duration.ofHours(2)

        /** La fenêtre de [length] qui finit à [now], sur la série [latest] (la plus récente ; `null` : aucune contraction). */
        fun of(latest: ContractionSeries?, now: Instant, length: Duration): ContractionWindow {
            val from = now.minus(length)
            val inside = latest?.entries.orEmpty().map { it.contraction }.filter { it.startedAt > from }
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
