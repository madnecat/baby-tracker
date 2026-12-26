package fr.candelaresi.serelina.ui.journal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.contraction.Contractions
import fr.candelaresi.serelina.ui.contraction.SeriesList
import fr.candelaresi.serelina.ui.contraction.read
import fr.candelaresi.serelina.ui.journal.day.DayZoom
import fr.candelaresi.serelina.ui.journal.period.MonthZoom
import fr.candelaresi.serelina.ui.journal.period.WeekZoom
import fr.candelaresi.serelina.ui.loading.RefusedNote
import fr.candelaresi.serelina.ui.main.followsContractions
import fr.candelaresi.serelina.ui.main.isChild
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.navigation.isDetail
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.group_contractions
import fr.candelaresi.serelina.ui.resources.journal_day
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.currentMinute
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/** Le temps de voir où est la saisie qu'on vient de corriger. */
private val ShownFor = 2.seconds

/**
 * Le Journal (planches H3.1 à H3.4, H9.9 à H9.13) : un jour, une semaine ou un mois. Sans état ni appel : [place] dit où
 * l'on est, [session] vient du serveur ou de la page de démonstration. Pour la personne enceinte, les séries de
 * [contractions] passent avant les jours (planche H8.6).
 */
@Composable
internal fun JournalScreen(navigator: Navigator, session: JournalSession, contractions: Contractions, place: JournalPlace, onPlace: (JournalPlace) -> Unit) = AppScreen(stringResource(Tab.Journal.label)) {
    val now = currentMinute()
    val today = LocalHouseholdClock.current.local(now).date
    val follows = session.person.followsContractions
    // Après la naissance, la fonction se masque, mais ses séries restent ici.
    val hasSeries = follows || !session.person.isChild && !contractions.read().value?.series.isNullOrEmpty()
    val onSeries = hasSeries && (place.series ?: follows)
    Column(Modifier.fillMaxSize()) {
        if (hasSeries) SeriesOrDays(onSeries) {
            navigator.closeDetail()
            onPlace(place.copy(series = it))
        }
        if (onSeries) return@Column SeriesList(navigator, session.person.id, contractions)
        // Un parent n'a que des médicaments et des températures : rien à comparer d'un jour à l'autre.
        JournalHeader(place, today, zooms = JournalGroup.Measures.any { it in session.groups }) {
            // Un autre jour : le détail ouvert à côté n'en fait plus partie.
            navigator.closeDetail()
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

/** Une contraction s'ouvre par-dessus sa série : les deux se ferment. */
private fun Navigator.closeDetail() {
    while (current.isDetail) back()
}

/** « Contractions » ou « Jour ». Un parent n'a ni semaine ni mois. */
@Composable
private fun SeriesOrDays(series: Boolean, onSeries: (Boolean) -> Unit) = SegmentedControl(
    listOf(stringResource(Res.string.group_contractions), stringResource(Res.string.journal_day)),
    if (series) 0 else 1,
    { onSeries(it == 0) },
    Modifier.fillMaxWidth().padding(bottom = Space.m),
    fill = true,
    small = true,
)
