package fr.candelaresi.serelina.domain.contraction

import fr.candelaresi.serelina.domain.EventId
import java.time.Duration
import java.time.Instant

/**
 * Une série de contractions (B-111 ; design/decisions.md « Contractions », C4) : des contractions sans
 * [NEW_SERIES_AFTER] de calme entre elles. Le calme se compte de la **fin** de la dernière contraction (la plus
 * tardive des fins, si des heures corrigées se chevauchent) au **début** de la suivante : à 59 min, même
 * série ; à 60 min ou plus, nouvelle série. Les séries sont recalculées à chaque lecture : corriger ou supprimer
 * une contraction peut couper une série en deux ou en réunir deux.
 *
 * Totalement neutre : la série donne des faits (nombre, écarts, durées), jamais de repère ni de consigne.
 */
class ContractionSeries private constructor(val entries: List<SeriesEntry>) {
    /** L'identifiant d'une série : celui de sa première contraction (il change si elle est supprimée). */
    val id: EventId get() = entries.first().contraction.id
    val startedAt: Instant get() = entries.first().contraction.startedAt
    val count: Int get() = entries.size

    /** La fin de la série ; `null` si une contraction est en cours. */
    val endedAt: Instant? get() = quietSince(entries.map { it.contraction })

    /** Les écarts début à début (la première contraction n'en a pas) ; `null` avec une seule contraction. */
    val gaps: Spread? get() = Spread.of(entries.mapNotNull { it.gapFromPrevious })

    /** Les durées des contractions finies ; `null` s'il n'y en a pas. */
    val durations: Spread? get() = Spread.of(entries.mapNotNull { it.contraction.duration })

    /** En cours : une contraction tourne, ou la dernière a fini il y a moins de [NEW_SERIES_AFTER] (H8.6 « Série en cours »). */
    fun isOngoing(now: Instant): Boolean {
        val end = endedAt ?: return true
        return Duration.between(end, now) < NEW_SERIES_AFTER
    }

    fun contains(contractionId: EventId): Boolean = entries.any { it.contraction.id == contractionId }

    companion object {
        /** Une nouvelle série commence après 1 h sans contraction (C4). */
        val NEW_SERIES_AFTER: Duration = Duration.ofHours(1)

        /**
         * Les contractions d'une personne groupées en séries, de la plus ancienne à la plus récente. L'ordre
         * reçu ne compte pas : elles sont triées par début (puis par identifiant, pour un ordre stable).
         */
        fun group(contractions: List<Contraction>): List<ContractionSeries> {
            val sorted = contractions.sortedWith(compareBy<Contraction> { it.startedAt }.thenBy { it.id.value })
            val series = mutableListOf<ContractionSeries>()
            var current = mutableListOf<Contraction>()
            for (contraction in sorted) {
                val quiet = quietSince(current)
                if (current.isNotEmpty() && quiet != null && Duration.between(quiet, contraction.startedAt) >= NEW_SERIES_AFTER) {
                    series += of(current)
                    current = mutableListOf()
                }
                current += contraction
            }
            if (current.isNotEmpty()) series += of(current)
            return series
        }

        private fun of(contractions: List<Contraction>): ContractionSeries =
            ContractionSeries(
                contractions.mapIndexed { index, contraction ->
                    val previous = contractions.getOrNull(index - 1)
                    SeriesEntry(contraction, previous?.let { Duration.between(it.startedAt, contraction.startedAt) })
                },
            )

        /** Depuis quand c'est calme : la plus tardive des fins ; `null` si une contraction est en cours (ou s'il n'y en a pas). */
        private fun quietSince(contractions: List<Contraction>): Instant? {
            if (contractions.isEmpty() || contractions.any { it.isRunning }) return null
            return contractions.maxOf { checkNotNull(it.endedAt) }
        }
    }
}

/** Une contraction dans sa série, avec l'écart depuis le **début** de la précédente (début à début, comme la 0.20). */
data class SeriesEntry(val contraction: Contraction, val gapFromPrevious: Duration?)
