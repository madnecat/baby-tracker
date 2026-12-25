package fr.candelaresi.serelina.ui.journal.period

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import fr.candelaresi.serelina.ui.components.FilterChip
import fr.candelaresi.serelina.ui.components.FilterChips
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalQuery
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.journal.JournalZoom
import fr.candelaresi.serelina.ui.journal.monday
import fr.candelaresi.serelina.ui.journal.monthStart
import fr.candelaresi.serelina.ui.journal.read
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.loading.StaleNote
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Le mois civil, une mesure au choix (planches H3.4, H9.12 et H9.13). */
@Composable
internal fun MonthZoom(session: JournalSession, place: JournalPlace, now: Instant, onPlace: (JournalPlace) -> Unit) {
    val today = LocalHouseholdClock.current.local(now).date
    val date = place.dateOr(today)
    val answer = session.reader.read(JournalQuery.Month(date.monthStart, place.measure))
    val month = remember(answer.value) { answer.value?.let(JournalPeriod::of) }
    val besideCard = LocalScreenContext.current.window != WindowClass.Compact
    fun openDay(day: LocalDate) = onPlace(place.copy(zoom = JournalZoom.Day).at(day, today))
    PeriodLayout(
        filters = {
            FilterChips {
                JournalGroup.Measures.filter { it in session.groups }.forEach { FilterChip(stringResource(it.label), it == place.measure) { onPlace(place.copy(measure = it)) } }
            }
        },
        chart = {
            if (month == null) NothingYet(answer.problem, session.reader::retry)
            else MonthCard(month, place.measure, today, date.takeIf { besideCard }) { if (besideCard) onPlace(place.at(it, today)) else openDay(it) }
        },
    ) {
        answer.value?.let { StaleNote(Instant.parse(it.serverNow), answer.problem, session.reader::retry) }
        if (month != null) MonthSummaryCard(month, date.monthStart, place.measure)
        if (besideCard) {
            // Le mois n'a que sa mesure : les trois du jour viennent de sa semaine.
            val week = session.reader.read(JournalQuery.Week(date.monday, place.weekGroups)).value
            DayCard(remember(week) { week?.let(JournalPeriod::of) }, date, today, session.groups) { openDay(date) }
        }
    }
}
