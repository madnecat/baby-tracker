package fr.candelaresi.serelina.ui.journal.slot

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.lane.Mark
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.journal.readDay
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

/** [marks] : les saisies voisines d'un créneau. [loading] : pas encore toutes connues. */
internal data class Neighbours(val marks: List<Mark>, val loading: Boolean)

/** Les saisies du même groupe autour de [slot], sans [except]. La frise agrandie passe parfois minuit : jusqu'à deux jours à lire. */
@Composable
internal fun JournalSession.neighbours(slot: Slot, now: Instant, except: String? = null): Neighbours {
    val clock = LocalHouseholdClock.current
    val zoom = slot.zoom(now)
    val today = clock.local(now).date
    val dates: Set<LocalDate> = setOf(clock.local(zoom.from).date, clock.local(slot.start).date, clock.local(zoom.to).date).filterTo(mutableSetOf()) { it <= today }
    val days = dates.map { readDay(it) }
    val marks = days.flatMap { it.value?.marks(JournalGroup.of(slot.kind).kinds).orEmpty() }.distinctBy { it.eventId }.filter { it.eventId != except }
    // Sans réseau, on ne bloque pas : le serveur garde le dernier mot.
    return Neighbours(marks, loading = days.any { it.value == null && it.problem == null })
}
