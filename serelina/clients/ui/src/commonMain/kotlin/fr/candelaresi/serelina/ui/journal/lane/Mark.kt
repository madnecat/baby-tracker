package fr.candelaresi.serelina.ui.journal.lane

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.TimelineSegmentResponse
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.start
import kotlin.time.Instant

/** Une saisie sur une frise. [to] : `null` tant qu'elle dure. Une saisie instantanée finit quand elle commence. */
@Immutable
internal data class Mark(val eventId: String, val kind: EventKind, val from: Instant, val to: Instant?) {
    fun end(now: Instant): Instant = to ?: maxOf(from, now)

    companion object {
        /** `null` : un type que cette version de l'app ne connaît pas. */
        fun of(segment: TimelineSegmentResponse): Mark? = EventKind.of(segment.type)?.let {
            Mark(segment.eventId, it, Instant.parse(segment.from), if (segment.running) null else Instant.parse(segment.to))
        }

        fun of(event: EventResponse): Mark? = event.kind?.let { Mark(event.id, it, event.start, event.end) }
    }
}
