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
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.EqualRow
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.TextAction
import fr.candelaresi.serelina.ui.event.eventName
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.journal.JournalDay
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.day.LaneCard
import fr.candelaresi.serelina.ui.journal.day.entryTitle
import fr.candelaresi.serelina.ui.journal.shownDay
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.LocalInSidePane
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.entry_change_hours
import fr.candelaresi.serelina.ui.resources.entry_change_time
import fr.candelaresi.serelina.ui.resources.entry_remove
import fr.candelaresi.serelina.ui.resources.ic_trash_2
import fr.candelaresi.serelina.ui.resources.tab_journal
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.currentMinute
import org.jetbrains.compose.resources.stringResource

/** Une saisie du jour affiché (planches H3.5, H9.9, H9.10). Effacée, ou partie sur un autre jour : l'écran se ferme. */
@Composable
internal fun EntryScreen(eventId: String, navigator: Navigator, session: JournalSession, place: JournalPlace) {
    val (day, problem) = session.shownDay(place)
    val found = day?.event(eventId)
    // Effacée, elle reste à l'écran le temps qu'il se ferme.
    var event by remember(eventId) { mutableStateOf(found) }
    if (found != null) event = found
    val back = { navigator.back(Screen.JournalEntry(eventId)) }
    // Hors de l'`AppScreen` : à côté de la liste, il s'arrange autrement et ce qui est dedans repartirait de zéro.
    val editing = event?.let { rememberEntryEditing(it) }
    if (day != null && found == null) LaunchedEffect(eventId) { back() }
    AppScreen(event?.let { eventName(it, day?.medications.orEmpty()) } ?: stringResource(Tab.Journal.label), back = BackLink(stringResource(Res.string.tab_journal), back)) {
        CompositionLocalProvider(LocalChildSex provides session.person.childSex) {
            ScrollingColumn(Modifier.imePadding()) {
                if (day == null) NothingYet(problem, session.reader::retry)
                if (day != null && editing != null) Entry(editing, day, navigator, session)
            }
        }
    }
}

@Composable
private fun Entry(editing: EntryEditing, day: JournalDay, navigator: Navigator, session: JournalSession) {
    val event = editing.edits.saved
    val now = currentMinute()
    val kind = event.kind
    val authors by session.reader.authors.collectAsStateWithLifecycle()
    // À côté de la liste, les frises sont déjà au-dessus. Médicaments et température n'en ont pas.
    val group = kind?.let(JournalGroup::of)
    if (group != null && group != JournalGroup.Medication && !LocalInSidePane.current) LaneCard(day, now, selected = event.id, only = group)
    Card(Modifier.fillMaxWidth()) {
        val title = entryTitle(editing.edits.shown, day.medications, now)
        var typed by remember { mutableStateOf(true) }
        OwnsSending(session.changes)
        OnDone(session.changes) { if (it == event.id) editing.saved() }
        Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
            EntryHeading(title, event, authors[event.enteredBy])
            EntryFacts(event)
            EntryEditors(editing.edits, { typed = it }, editing::change)
            // Rien ne part sans « Enregistrer », qui n'apparaît que s'il y a quelque chose à enregistrer.
            Appearing(Unit.takeIf { editing.edits.any }) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    SaveButton(session.changes, { session.changes.change(event.id, editing.send()) }, enabled = typed)
                }
            }
            val changeHours = { navigator.open(Screen.JournalHours(event.id)) }
            val remove = { navigator.openPanel(Panel.RemoveEntry(event.id, event.personId)) }
            val hours = kind?.let { stringResource(if (it.lasts) Res.string.entry_change_hours else Res.string.entry_change_time) }
            if (LocalInSidePane.current) {
                // Côte à côte (planche H9.9).
                EqualRow(Modifier.fillMaxWidth()) {
                    if (hours != null) SecondaryButton(hours, changeHours, size = ButtonSize.Card)
                    SecondaryButton(stringResource(Res.string.entry_remove), remove, size = ButtonSize.Card)
                }
            } else {
                if (hours != null) SecondaryButton(hours, changeHours, Modifier.fillMaxWidth(), ButtonSize.Card)
                TextAction(stringResource(Res.string.entry_remove), remove, Modifier.fillMaxWidth(), icon = Res.drawable.ic_trash_2)
            }
        }
    }
}
