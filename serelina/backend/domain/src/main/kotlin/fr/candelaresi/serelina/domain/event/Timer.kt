package fr.candelaresi.serelina.domain.event

import java.time.Duration
import java.time.Instant

/** Une action sur un minuteur en cours (`POST …/events/{eventId}/timer`). */
enum class TimerAction(override val code: String) : DetailCode {
    PAUSE("pause"),
    RESUME("resume"),
    SWITCH_SIDE("switchSide"),
    STOP("stop"),
}

/**
 * L'objet métier des minuteurs (B-107 ; DDD léger, décision du 2026-12-15) : démarré, en pause, arrêté.
 *
 * - **Deux au plus** par personne, et jamais deux du même type (une seule tétée en cours) : [checkCanStart].
 * - Le serveur tient les comptes : chaque action dit seulement « quoi » et « quand » ; le temps de chaque
 *   côté et les pauses s'en déduisent. Deux téléphones qui agissent sur le même minuteur ne s'écrasent pas :
 *   une pause déjà faite par l'autre ne fait rien, et une heure plus ancienne que le dernier changement
 *   (horloges un peu différentes) compte comme ce changement.
 * - Pause, reprise et changement de côté sont propres à la tétée (H2.4) ; le sommeil, la sortie, le tummy
 *   time et la contraction ne font que s'arrêter (« Réveil », H2.10).
 */
object Timer {
    /** Le plus de minuteurs en même temps pour une personne. */
    const val MAX_RUNNING = 2

    /** Un minuteur de [type] peut-il démarrer, avec ceux qui tournent déjà pour cette personne ? */
    fun checkCanStart(type: EventType, running: List<Event>): EventOutcome<Unit> = checked {
        if (running.any { it.type == type }) {
            refuse(EventProblem.TIMER_LIMIT_REACHED, "type", "A timer of this type is already running for this person")
        }
        if (running.size >= MAX_RUNNING) refuse(EventProblem.TIMER_LIMIT_REACHED, null, "Two timers are already running for this person")
    }

    /** Une action à [at] (déjà au moins le début, au plus 5 minutes dans le futur). */
    fun act(event: Event, action: TimerAction, at: Instant, now: Instant): EventOutcome<Event> = checked {
        if (!event.isRunning) refuse(EventProblem.TIMER_NOT_RUNNING, null, "This entry is not a running timer")
        Event.checkNotAhead("at", at, now)
        if (at < event.startedAt) refuse(EventProblem.TIMES_INVALID, "at", "Before the start of the timer")
        if (action == TimerAction.STOP) return@checked stopped(event, at, now, field = "at")
        val feed = event.details as? BreastfeedingDetails ?: invalid("action", "Only a breastfeeding timer pauses or switches side")
        val time = maxOf(at, feed.lastChange(event.startedAt))
        event.copy(
            details = when (action) {
                TimerAction.PAUSE -> feed.paused(time)
                TimerAction.RESUME -> feed.resumed(time)
                TimerAction.SWITCH_SIDE -> feed.switched(time)
                TimerAction.STOP -> error("handled above")
            },
        )
    }

    /** Arrête le minuteur à [at] (action `stop`, ou fin envoyée par un `PATCH`). */
    internal fun stopped(event: Event, at: Instant, now: Instant, field: String): Event {
        if (!event.isRunning) refuse(EventProblem.TIMER_NOT_RUNNING, null, "This entry is not a running timer")
        if (at < event.startedAt) refuse(EventProblem.TIMES_INVALID, field, "End must be after start")
        Event.checkNotAhead(field, at, now)
        val feed = event.details as? BreastfeedingDetails ?: return event.copy(endedAt = at)
        val end = maxOf(at, feed.lastChange(event.startedAt))
        return event.copy(endedAt = end, details = feed.stoppedAt(end).fittedTo(event.startedAt, end))
    }
}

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

private fun BreastfeedingDetails.paused(at: Instant): BreastfeedingDetails {
    if (isPaused) return this
    if (pauses.size >= BreastfeedingDetails.MAX_PAUSES) invalid("action", "Too many pauses for one feed")
    return copy(sides = counted(at), sideSince = null, pauses = pauses + Pause(at, null))
}

private fun BreastfeedingDetails.resumed(at: Instant): BreastfeedingDetails {
    if (!isPaused) return this
    return copy(pauses = pauses.dropLast(1) + pauses.last().copy(to = at), sideSince = at)
}

/** « Changer » (H2.4) : l'autre côté compte à partir de [at]. En pause, la tétée reste en pause. */
private fun BreastfeedingDetails.switched(at: Instant): BreastfeedingDetails {
    val next = (currentSide ?: firstSide ?: Side.LEFT).other()
    if (isPaused) return copy(currentSide = next)
    return copy(sides = counted(at), currentSide = next, sideSince = at)
}

private fun BreastfeedingDetails.stoppedAt(at: Instant): BreastfeedingDetails {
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
