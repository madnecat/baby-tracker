package fr.candelaresi.serelina.ui.journal.period

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import fr.candelaresi.serelina.ui.components.FilterChip
import fr.candelaresi.serelina.ui.components.FilterChips
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalQuery
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.JournalZoom
import fr.candelaresi.serelina.ui.journal.monday
import fr.candelaresi.serelina.ui.journal.read
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** La semaine : sept colonnes, minuit en haut, et leur moyenne (planches H3.3 et H9.11). */
@Composable
internal fun WeekZoom(session: JournalSession, place: JournalPlace, now: Instant, onPlace: (JournalPlace) -> Unit) {
    val today = LocalHouseholdClock.current.local(now).date
    val date = place.dateOr(today)
    val answer = session.reader.read(JournalQuery.Week(date.monday, place.weekGroups))
    val week = remember(answer.value) { answer.value?.let(JournalPeriod::of) }
    // Sur téléphone, un appui ouvre le jour. Ailleurs, il le choisit, et la carte à côté le résume.
    val besideCard = LocalScreenContext.current.window != WindowClass.Compact
    fun openDay(day: LocalDate) = onPlace(place.copy(zoom = JournalZoom.Day).at(day, today))
    PeriodLayout(
        filters = {
            FilterChips {
                session.groups.forEach { FilterChip(stringResource(it.label), it in place.weekGroups, several = true) { onPlace(place.toggled(it)) } }
            }
        },
        chart = {
            if (week == null) NothingYet(answer.problem, session.reader::retry)
            else WeekCard(week, now, today, date.takeIf { besideCard }) { if (besideCard) onPlace(place.at(it, today)) else openDay(it) }
        },
    ) {
        answer.value?.let { StaleNote(Instant.parse(it.serverNow), answer.problem, session.reader::retry) }
        if (week != null) {
            WeekSummaryCard(week, date.monday, today, session.groups)
            if (besideCard) DayCard(week, date, today, session.groups) { openDay(date) }
        }
    }
}
