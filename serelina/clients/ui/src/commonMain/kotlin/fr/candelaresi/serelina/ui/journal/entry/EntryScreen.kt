package fr.candelaresi.serelina.ui.journal.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.ui.child.LocalChildSex
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.event.eventName
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.pauseTime
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.journal.JournalDay
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.day.entryTitle
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.journal.readDay
import fr.candelaresi.serelina.ui.journal.shownDay
import fr.candelaresi.serelina.ui.journal.slot.OverlapNote
import fr.candelaresi.serelina.ui.journal.slot.SlotTimes
import fr.candelaresi.serelina.ui.journal.slot.ZoomedLane
import fr.candelaresi.serelina.ui.journal.slot.neighbours
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLine
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.LocalInSidePane
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.entry_remove
import fr.candelaresi.serelina.ui.resources.group_contractions
import fr.candelaresi.serelina.ui.resources.log_save
import fr.candelaresi.serelina.ui.resources.tab_journal
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.currentMinute
import kotlin.time.Duration
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** Une saisie du jour affiché (planches H3.5, H9.9, H9.10), ou d'une série de contractions. Effacée, ou partie sur un autre jour : l'écran se ferme. */
@Composable
internal fun EntryScreen(screen: Screen.JournalEntry, navigator: Navigator, session: JournalSession, place: JournalPlace) {
    val eventId = screen.eventId
    val (day, problem) = if (screen.day != null) session.readDay(screen.day) else session.shownDay(place)
    val found = day?.event(eventId)
    // Effacée, elle reste à l'écran le temps qu'il se ferme.
    var event by remember(eventId) { mutableStateOf(found) }
    if (found != null) event = found
    val fromSeries = screen.day != null
    val back = BackLink(stringResource(if (fromSeries) Res.string.group_contractions else Res.string.tab_journal)) { navigator.back(screen) }
    // Hors de l'`AppScreen` : à côté de la liste, il s'arrange autrement et ce qui est dedans repartirait de zéro.
    val editing = event?.let { rememberEntryEditing(it) }
    if (day != null && found == null) LaunchedEffect(eventId) { back.onClick() }
    AppScreen(event?.let { eventName(it, day?.medications.orEmpty()) } ?: stringResource(Tab.Journal.label), back = back) {
        CompositionLocalProvider(LocalChildSex provides session.person.childSex) {
            ScrollingColumn(Modifier.imePadding()) {
                // À côté de la liste, l'écran n'a pas d'en-tête : le retour mène à la série, au même endroit.
                if (fromSeries && LocalInSidePane.current) BackLine(back)
                if (day == null) NothingYet(problem, session.reader::retry)
                if (day != null && editing != null) Entry(editing, day, screen, navigator, session)
            }
        }
    }
}

@Composable
private fun Entry(editing: EntryEditing, day: JournalDay, screen: Screen.JournalEntry, navigator: Navigator, session: JournalSession) {
    val edits = editing.edits
    val event = edits.saved
    val now = currentMinute()
    val authors by session.reader.authors.collectAsStateWithLifecycle()
    var typed by remember { mutableStateOf(true) }
    OwnsSending(session.changes)
    val stays = LocalInSidePane.current && screen.day == null
    OnDone(session.changes) {
        if (it != event.id) return@OnDone
        editing.saved()
        // Tout est parti : retour au Journal ou à la série, comme une feuille se ferme. À côté de la liste, le détail reste.
        if (!stays && !editing.edits.any) {
            session.changes.justChanged = event.id
            navigator.back(screen)
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
            EntryHeading(entryTitle(edits.shown, day.medications, now), event)
            val hoursFit = edits.slot == null || entryHours(edits.slot, edits, day, session, now) { editing.change(edits.withHours(it)) }
            EntryFacts(edits.shown)
            EntryEditors(edits, { typed = it }, editing::change)
            EntryAuthor(event, authors[event.enteredBy])
            if (edits.any) NotSavedNote(session.changes.problem)
            EqualRow(Modifier.fillMaxWidth()) {
                SecondaryButton(stringResource(Res.string.entry_remove), { navigator.openPanel(Panel.RemoveEntry(event.id, event.personId)) })
                // Rien ne part sans « Enregistrer », qui n'apparaît que s'il y a quelque chose à enregistrer.
                if (edits.any) {
                    PrimaryButton(stringResource(Res.string.log_save), { session.changes.change(event.id, editing.send()) }, enabled = typed && hoursFit, busy = session.changes.sending)
                }
            }
        }
    }
}

/** Ses heures, sur la frise agrandie et dessous (planches H3.6 et H2.11). La réponse : si on peut les enregistrer. */
@Composable
private fun entryHours(slot: Slot, edits: EntryEdits, day: JournalDay, session: JournalSession, now: Instant, onChange: (Slot) -> Unit): Boolean {
    val (others, loading) = session.neighbours(slot, now, except = edits.saved.id)
    ZoomedLane(title = null, slot, others, now, movable = edits.saved.pauseTime == Duration.ZERO, onChange = onChange)
    SlotTimes(slot, day.date, now, onChange)
    if (!edits.hoursChanged) return true
    // Déjà l'une sur l'autre : on peut toujours corriger, même en partie.
    val overlaps = (slot.overlapped(others, now) - edits.savedSlot?.overlapped(others, now).orEmpty().toSet()).isNotEmpty()
    if (overlaps) OverlapNote(slot.kind)
    return !overlaps && !loading
}
