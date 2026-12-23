package fr.candelaresi.serelina.domain.event

import java.time.Duration
import java.time.Instant

// Le calcul des temps d'une tétée (B-107 ; base-de-donnees.md, `details` d'une tétée) : temps de chaque côté,
// pauses, début corrigé, fin. Appelé seulement par les objets métier [Timer] (pause, reprise, changement de
// côté, arrêt) et [Event] (correction des heures) ; ces fonctions ne vérifient pas que le minuteur tourne.

/** Le dernier changement d'état d'une tétée : début, changement de côté, début ou fin d'une pause. */
internal fun BreastfeedingDetails.lastChange(startedAt: Instant): Instant =
    (listOfNotNull(startedAt, sideSince) + pauses.flatMap { listOfNotNull(it.from, it.to) }).max()

/** Le côté en cours compte jusqu'à [at]. */
private fun BreastfeedingDetails.counted(at: Instant): SideTimes {
    val base = sides ?: SideTimes.ZERO
    val side = currentSide ?: return base
    val since = sideSince ?: return base
    return base.plus(side, Duration.between(since, at).seconds)
}

/** « Pause » (H2.4) à [at] : le côté en cours arrête de compter. Déjà en pause : rien ne change. */
internal fun BreastfeedingDetails.paused(at: Instant): BreastfeedingDetails {
    if (isPaused) return this
    if (pauses.size >= BreastfeedingDetails.MAX_PAUSES) invalid("action", "Too many pauses for one feed")
    return copy(sides = counted(at), sideSince = null, pauses = pauses + Pause(at, null))
}

/** « Reprendre » à [at] : la pause se termine et le côté en cours recompte. Pas en pause : rien ne change. */
internal fun BreastfeedingDetails.resumed(at: Instant): BreastfeedingDetails {
    if (!isPaused) return this
    return copy(pauses = pauses.dropLast(1) + pauses.last().copy(to = at), sideSince = at)
}

/**
 * Changer de côté (H2.4) à [at] : [to] compte à partir de là, ou l'autre côté s'il est absent. Déjà de ce côté : rien ne
 * change, le téléphone était en retard. En pause, la tétée reste en pause.
 */
internal fun BreastfeedingDetails.switched(at: Instant, to: Side?): BreastfeedingDetails {
    val current = currentSide ?: firstSide ?: Side.LEFT
    val next = to ?: current.other()
    if (next == current) return this
    if (isPaused) return copy(currentSide = next)
    return copy(sides = counted(at), currentSide = next, sideSince = at)
}

/** L'arrêt à [at] : la pause en cours se termine, le côté en cours est compté, l'état du minuteur se vide. */
internal fun BreastfeedingDetails.stoppedAt(at: Instant): BreastfeedingDetails {
    val closed = if (isPaused) pauses.dropLast(1) + pauses.last().copy(to = at) else pauses
    val total = if (isPaused) sides else counted(at)
    return copy(sides = total, pauses = closed, currentSide = null, sideSince = null)
}

/**
 * Le début d'une tétée corrigé (H2.11) : les pauses d'avant le nouveau début disparaissent ou sont coupées,
 * et le côté en cours compte au plus tôt à partir du nouveau début.
 */
internal fun BreastfeedingDetails.movedStart(oldStart: Instant, newStart: Instant): BreastfeedingDetails {
    if (newStart == oldStart) return this
    val kept = pauses.mapNotNull { p ->
        when {
            p.to != null && p.to <= newStart -> null
            p.from < newStart -> p.copy(from = newStart)
            else -> p
        }
    }
    val since = sideSince?.let { if (it == oldStart || it < newStart) newStart else it }
    return copy(pauses = kept, sideSince = since)
}

/**
 * Une tétée terminée tenue dans ses heures [start]–[end] (correction, arrêt) : les pauses coupées à ses
 * bornes, et le temps des côtés ramené à la durée sans pauses s'il la dépasse, en gardant la répartition.
 */
internal fun BreastfeedingDetails.fittedTo(start: Instant, end: Instant): BreastfeedingDetails {
    val kept = pauses.mapNotNull { p ->
        val from = maxOf(p.from, start)
        val to = minOf(p.to ?: end, end)
        if (to > from) Pause(from, to) else null
    }
    val active = Duration.between(start, end).seconds - kept.sumOf { Duration.between(it.from, checkNotNull(it.to)).seconds }
    val times = sides ?: return copy(pauses = kept)
    if (times.totalSeconds <= active) return copy(pauses = kept)
    val left = (times.leftSeconds.toLong() * active / times.totalSeconds).toInt()
    return copy(pauses = kept, sides = SideTimes(left, (active - left).toInt()))
}
