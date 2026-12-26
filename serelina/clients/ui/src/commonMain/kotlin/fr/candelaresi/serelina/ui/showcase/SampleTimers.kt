package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.currentSide
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.paused
import fr.candelaresi.serelina.ui.event.pausedSince
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.timeOn
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.today.TodayActions
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun sampleTimers(personId: String, now: Instant): List<EventResponse> = listOf(
    feed(personId, now - (8.minutes + 12.seconds), Side.Left),
    sampleEvent("outing", personId, EventKind.Outing.code, now - (1.hours + 4.minutes + 10.seconds), end = null),
)

private fun feed(personId: String, start: Instant, side: Side) = sampleFeed("feed", personId, start, side)

internal fun sampleFeed(id: String, personId: String, start: Instant, side: Side) =
    sampleEvent(id, personId, EventKind.Breastfeeding.code, start, end = null, details = feedDetails(side, start, emptyMap()))

/** L'état d'une tétée en cours, comme l'écrit le serveur. [since] : `null` en pause. */
private fun feedDetails(side: Side, since: Instant?, counted: Map<Side, Duration>, pausedAt: Instant? = null) = buildJsonObject {
    put("currentSide", side.code)
    if (since != null) put("sideSince", since.toString())
    put("sides", buildJsonObject { counted.forEach { (side, time) -> put(side.code, time.inWholeSeconds) } })
    if (pausedAt != null) put("pauses", JsonArray(listOf(buildJsonObject { put("from", pausedAt.toString()) })))
}

/** Les boutons des minuteurs, sans serveur. */
internal class SampleTimers(
    private val timers: () -> List<EventResponse>,
    private val onTimers: (List<EventResponse>) -> Unit,
    private val personId: String,
    private val clock: HouseholdClock,
    private val contractions: SampleContractions,
) : TodayActions {
    override var endedFeed by mutableStateOf<EventResponse?>(null)
        private set

    override fun endedFeedShown() {
        endedFeed = null
    }

    override fun timer(event: EventResponse, action: TimerAction) {
        if (event.kind == EventKind.Contraction) return contractions.stop()
        val now = clock.now()
        val counted = Side.entries.associateWith { event.timeOn(it, now) }
        val side = event.currentSide ?: Side.Left
        val details = when (action) {
            TimerAction.Stop -> {
                if (event.kind == EventKind.Breastfeeding) endedFeed = event.copy(endedAt = now.toString(), details = feedDetails(side, null, counted))
                return onTimers(timers().filter { it.id != event.id })
            }
            TimerAction.Pause -> feedDetails(side, null, counted, pausedAt = now)
            TimerAction.Resume -> feedDetails(side, now, counted)
        }
        change(event, details)
    }

    override fun switchSide(event: EventResponse, side: Side) {
        val now = clock.now()
        val counted = Side.entries.associateWith { event.timeOn(it, now) }
        change(event, feedDetails(side, now.takeUnless { event.paused }, counted, pausedAt = event.pausedSince.takeIf { event.paused }))
    }

    private fun change(event: EventResponse, details: JsonObject) =
        onTimers(timers().map { if (it.id == event.id) it.copy(details = details) else it })

    override fun startFeed(side: Side) = onTimers(timers() + feed(personId, clock.now(), side))
    override fun startContraction() = contractions.start()
    override fun cancel(event: EventResponse) = contractions.cancel()
    override fun answerSuggestion(accept: Boolean) = Unit
    override fun retry() = Unit
}
