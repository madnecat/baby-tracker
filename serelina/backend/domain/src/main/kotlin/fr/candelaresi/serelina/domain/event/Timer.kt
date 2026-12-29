package fr.candelaresi.serelina.domain.event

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
 *   une pause ou un côté déjà mis par l'autre ne fait rien, et une heure plus ancienne que le dernier changement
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

    /** Une action à [at] (déjà au moins le début, au plus 5 minutes dans le futur). [side] : voir [switched]. */
    fun act(event: Event, action: TimerAction, at: Instant, now: Instant, side: Side? = null): EventOutcome<Event> = checked {
        if (!event.isRunning) refuse(EventProblem.TIMER_NOT_RUNNING, null, "This entry is not a running timer")
        Event.checkRealistic("at", at, now)
        if (at < event.startedAt) refuse(EventProblem.TIMES_INVALID, "at", "Before the start of the timer")
        if (action == TimerAction.STOP) return@checked stopped(event, at, now, field = "at")
        val feed = event.details as? BreastfeedingDetails ?: invalid("action", "Only a breastfeeding timer pauses or switches side")
        val time = maxOf(at, feed.lastChange(event.startedAt))
        event.copy(
            details = when (action) {
                TimerAction.PAUSE -> feed.paused(time)
                TimerAction.RESUME -> feed.resumed(time)
                TimerAction.SWITCH_SIDE -> feed.switched(time, side)
                TimerAction.STOP -> error("handled above")
            },
        )
    }

    /** Arrête le minuteur à [at] (action `stop`, ou fin envoyée par un `PATCH`). */
    internal fun stopped(event: Event, at: Instant, now: Instant, field: String): Event {
        if (!event.isRunning) refuse(EventProblem.TIMER_NOT_RUNNING, null, "This entry is not a running timer")
        if (at < event.startedAt) refuse(EventProblem.TIMES_INVALID, field, "End must be after start")
        Event.checkRealistic(field, at, now)
        val feed = event.details as? BreastfeedingDetails ?: return event.copy(endedAt = at)
        val end = maxOf(at, feed.lastChange(event.startedAt))
        return event.copy(endedAt = end, details = feed.stoppedAt(end).fittedTo(event.startedAt, end))
    }
}
