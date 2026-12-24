package fr.candelaresi.serelina.ui.journal.entry

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.eventName
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.day.mainDetail
import fr.candelaresi.serelina.ui.journal.shownDay
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.entry_remove
import fr.candelaresi.serelina.ui.resources.entry_remove_text
import fr.candelaresi.serelina.ui.resources.log_cancel
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.time.listTime
import org.jetbrains.compose.resources.stringResource

/**
 * « Supprimer cette saisie ? ». Une question plutôt qu'un « Annuler » après coup : la renvoyer au serveur perdrait qui
 * l'avait notée et ses pauses. Une saisie se renote : pas de rouge.
 */
@Composable
internal fun RemoveEntrySheet(eventId: String, session: JournalSession, place: JournalPlace, close: () -> Unit) {
    val (day, problem) = session.shownDay(place)
    if (day == null) return NothingYet(problem, session.reader::retry)
    OwnsSending(session.removal)
    OnDone(session.removal) { close() }
    // Effacée, d'ici ou par l'autre parent : la question reste à l'écran le temps que la feuille se ferme.
    val gone = day.event(eventId) == null
    LaunchedEffect(gone) { if (gone) close() }
    val event = remember { day.event(eventId) } ?: return
    val name = listOfNotNull(eventName(event, day.medications), mainDetail(event, currentMinute())).joinToString(SEPARATOR)
    Text(stringResource(Res.string.entry_remove_text, name, listTime(event.start)), style = Serelina.type.body)
    SaveButton(session.removal, { session.removal.remove(event.id) }, text = stringResource(Res.string.entry_remove))
    SecondaryButton(stringResource(Res.string.log_cancel), close, Modifier.fillMaxWidth())
}
