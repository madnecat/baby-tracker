package fr.candelaresi.serelina.ui.journal.day

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.JournalEntryResponse
import fr.candelaresi.serelina.contract.MedicationNameResponse
import fr.candelaresi.serelina.contract.TimelineSegmentResponse
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.journal.JournalGroup
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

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

@Immutable
internal class Lane(val group: JournalGroup, val marks: List<Mark>)

/** Un jour du Journal, prêt à dessiner. [from], [to] : minuit et minuit, 23 ou 25 h un jour de changement d'heure. */
@Immutable
internal class JournalDay(
    val date: LocalDate,
    val from: Instant,
    val to: Instant,
    /** Une frise par type, trois au plus : le serveur choisit. Vide pour la fiche d'un parent. */
    val lanes: List<Lane>,
    /** `null` : la fonction n'est pas activée. */
    val outings: List<Mark>?,
    /** De la plus récente à la plus ancienne, avec celle commencée la veille. */
    val entries: List<JournalEntryResponse>,
    val medications: List<MedicationNameResponse>,
) {
    fun event(id: String): EventResponse? = entries.find { it.event.id == id }?.event

    /** Les saisies d'un type, entières : elles dépassent parfois du jour. */
    fun marks(kinds: Set<EventKind>): List<Mark> = entries.mapNotNull { Mark.of(it.event) }.filter { it.kind in kinds }

    companion object {
        fun of(day: JournalDayResponse) = JournalDay(
            LocalDate.parse(day.date),
            Instant.parse(day.from),
            Instant.parse(day.to),
            day.lanes.mapNotNull { lane -> JournalGroup.of(lane.group)?.let { Lane(it, lane.segments.mapNotNull(Mark::of)) } },
            day.outings?.mapNotNull(Mark::of),
            day.entries,
            day.medicationNames,
        )
    }
}
