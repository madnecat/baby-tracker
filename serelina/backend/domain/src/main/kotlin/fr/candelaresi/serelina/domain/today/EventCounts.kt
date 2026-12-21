package fr.candelaresi.serelina.domain.today

import fr.candelaresi.serelina.domain.event.DiaperDetails
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventType
import java.time.Instant

/**
 * Les compteurs des cartes (H1.1 « 5 repas · 2 couches · 1 médicament », H1.2 « 8 repas · 6 couches », H1.14
 * « 2 médicaments · 1 température ») : les saisies **commencées** dans `[from, to)`. Un repas est une tétée ou un
 * biberon (design/decisions.md : « repas comptés, tétées et biberons empilés »).
 */
data class EventCounts(
    val feeds: Int,
    val breastfeeds: Int,
    val bottles: Int,
    val diapers: Int,
    val wetDiapers: Int,
    val dirtyDiapers: Int,
    val medications: Int,
    val temperatures: Int,
) {
    companion object {
        fun of(events: List<Event>, from: Instant, to: Instant): EventCounts {
            val inside = events.filter { it.startedAt >= from && it.startedAt < to }
            fun count(type: EventType) = inside.count { it.type == type }
            val diapers = inside.mapNotNull { it.details as? DiaperDetails }
            return EventCounts(
                feeds = count(EventType.BREASTFEEDING) + count(EventType.BOTTLE),
                breastfeeds = count(EventType.BREASTFEEDING),
                bottles = count(EventType.BOTTLE),
                diapers = diapers.size,
                wetDiapers = diapers.count { it.wet },
                dirtyDiapers = diapers.count { it.dirty },
                medications = count(EventType.MEDICATION),
                temperatures = count(EventType.TEMPERATURE),
            )
        }
    }
}
