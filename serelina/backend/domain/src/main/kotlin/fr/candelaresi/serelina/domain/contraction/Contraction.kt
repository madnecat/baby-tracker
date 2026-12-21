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
