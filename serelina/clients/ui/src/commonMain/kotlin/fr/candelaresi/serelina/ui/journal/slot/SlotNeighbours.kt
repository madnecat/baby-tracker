package fr.candelaresi.serelina.ui.journal.slot

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.day.Mark
import fr.candelaresi.serelina.ui.journal.readDay
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** Les saisies du même groupe autour de [slot], sans [except]. La frise agrandie passe parfois minuit : jusqu'à deux jours à lire. */
@Composable
internal fun JournalSession.marksAround(slot: Slot, now: Instant, except: String? = null): List<Mark> {
    val clock = LocalHouseholdClock.current
    val zoom = slot.zoom(now)
    val today = clock.local(now).date
    val days: Set<LocalDate> = setOf(clock.local(zoom.from).date, clock.local(slot.start).date, clock.local(zoom.to).date).filterTo(mutableSetOf()) { it <= today }
    val kinds: Set<EventKind> = JournalGroup.of(slot.kind).kinds
    return days.flatMap { readDay(it).first?.marks(kinds).orEmpty() }.distinctBy { it.eventId }.filter { it.eventId != except }
}
