package fr.candelaresi.serelina.ui.journal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.journal.day.DayZoom
import fr.candelaresi.serelina.ui.journal.period.MonthZoom
import fr.candelaresi.serelina.ui.journal.period.WeekZoom
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.currentMinute
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Le temps de voir où est la saisie qu'on vient de corriger. */
private val ShownFor = 2.seconds

/**
 * Le Journal (planches H3.1 à H3.4, H9.9 à H9.13) : un jour, une semaine ou un mois. Sans état ni appel : [place] dit où
 * l'on est, [session] vient du serveur ou de la page de démonstration.
 */
@Composable
internal fun JournalScreen(navigator: Navigator, session: JournalSession, place: JournalPlace, onPlace: (JournalPlace) -> Unit) = AppScreen(stringResource(Tab.Journal.label)) {
    val now = currentMinute()
    val today = LocalHouseholdClock.current.local(now).date
    Column(Modifier.fillMaxSize()) {
        // Un parent n'a que des médicaments et des températures : rien à comparer d'un jour à l'autre.
        JournalHeader(place, today, zooms = JournalGroup.Measures.any { it in session.groups }) {
            // Un autre jour : le détail ouvert à côté n'en fait plus partie.
            (navigator.current as? Screen.JournalEntry)?.let(navigator::back)
            onPlace(it)
        }
        RefusedNote(session.reader.missed, session.reader::retry)
        val changed = session.changes.justChanged
        LaunchedEffect(changed) {
            if (changed != null) delay(ShownFor)
            session.changes.justChanged = null
        }
        Box(Modifier.weight(1f)) {
            when (place.zoom) {
                JournalZoom.Day -> DayZoom(navigator, session, place, now, onPlace)
                JournalZoom.Week -> WeekZoom(session, place, now, onPlace)
                JournalZoom.Month -> MonthZoom(session, place, now, onPlace)
            }
        }
    }
}
