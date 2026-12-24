package fr.candelaresi.serelina.ui.journal.slot

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.eventName
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.pauseTime
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.journal.JournalDay
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.journal.shownDay
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.entry_change_hours
import fr.candelaresi.serelina.ui.resources.entry_change_time
import fr.candelaresi.serelina.ui.resources.entry_remove
import fr.candelaresi.serelina.ui.resources.slot_confirm
import fr.candelaresi.serelina.ui.resources.slot_hint
import fr.candelaresi.serelina.ui.resources.slot_hint_single
import fr.candelaresi.serelina.ui.resources.tab_journal
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.time.durationText
import kotlin.time.Duration
import org.jetbrains.compose.resources.stringResource

/** Corriger les heures d'une saisie en glissant ses poignées (planches H3.6 et H2.11). */
@Composable
internal fun HoursScreen(eventId: String, navigator: Navigator, session: JournalSession, place: JournalPlace) {
    val (day, problem) = session.shownDay(place)
    val event = day?.event(eventId)
    val back = { navigator.back(Screen.JournalHours(eventId)) }
    // Effacée entre-temps, ou un type que cette version ne connaît pas.
    if (day != null && event?.kind == null) LaunchedEffect(eventId) { back() }
    val slot = event?.let(::slotOf)
    if (day == null) return AppScreen(stringResource(Res.string.entry_change_hours), back = BackLink(stringResource(Res.string.tab_journal), back)) { NothingYet(problem, session.reader::retry) }
    if (slot != null) Hours(event, slot, day, session, onRemove = { navigator.openPanel(Panel.RemoveEntry(eventId, event.personId)) }, back)
}

@Composable
private fun Hours(event: EventResponse, original: Slot, day: JournalDay, session: JournalSession, onRemove: () -> Unit, back: () -> Unit) {
    val now = currentMinute()
    // Telles qu'à l'ouverture : seules les heures touchées ici partent. Un minuteur arrêté entre-temps repart de ses heures.
    val opened by rememberSerializable(event.id, original.running, stateSerializer = Slot.serializer()) { mutableStateOf(original) }
    var slot by rememberSerializable(event.id, original.running, stateSerializer = Slot.serializer()) { mutableStateOf(original) }
    val (others, loading) = session.neighbours(slot, now, except = event.id)
    val name = eventName(event, day.medications)
    OwnsSending(session.changes)
    OnDone(session.changes) { if (it == event.id) back() }

    SlotLayout(
        stringResource(if (slot.single) Res.string.entry_change_time else Res.string.entry_change_hours),
        back,
        lane = { ZoomedLane(name, slot, others, now, movable = event.pauseTime == Duration.ZERO) { slot = it } },
    ) {
        Text(listOfNotNull(name, if (slot.single) null else durationText((slot.shownEnd(now) - slot.start - event.pauseTime).coerceAtLeast(Duration.ZERO))).joinToString(SEPARATOR), style = Serelina.type.sheetTitle)
        SlotTimes(slot, day.date, now) { slot = it }
        Text(stringResource(if (slot.end == null) Res.string.slot_hint_single else Res.string.slot_hint), color = Serelina.colors.text2, style = Serelina.type.label)
        // Déjà l'une sur l'autre : on peut toujours corriger, même en partie.
        val overlaps = (slot.overlapped(others, now) - opened.overlapped(others, now).toSet()).isNotEmpty()
        if (overlaps) OverlapNote(slot.kind)
        NotSavedNote(session.changes.problem)
        EqualRow(Modifier.fillMaxWidth()) {
            SecondaryButton(stringResource(Res.string.entry_remove), onRemove)
            PrimaryButton(
                stringResource(Res.string.slot_confirm),
                { if (slot == opened) back() else session.changes.change(event.id, slot.changesTo(event, opened)) },
                enabled = !overlaps && !loading,
                busy = session.changes.sending,
            )
        }
    }
}

/** `null` : un type que cette version de l'app ne connaît pas. */
private fun slotOf(event: EventResponse): Slot? = event.kind?.let { Slot(it, event.start, event.end.takeIf { _ -> it.lasts }, running = it.lasts && event.end == null) }

/** Seulement l'heure touchée : l'autre garde ses secondes, et ce que l'autre parent en a fait. */
private fun Slot.changesTo(event: EventResponse, opened: Slot): PatchEventRequest {
    val newStart = start.takeIf { it != opened.start }
    val newEnd = end.takeIf { it != opened.end }
    val after = copy(start = newStart ?: event.start, end = newEnd ?: event.end)
    return PatchEventRequest(newStart?.toString(), newEnd?.toString(), details = event.sidesAfter(after))
}
