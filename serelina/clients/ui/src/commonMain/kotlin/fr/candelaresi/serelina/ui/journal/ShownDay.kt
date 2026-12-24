package fr.candelaresi.serelina.ui.journal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.journal.day.JournalDay
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.currentMinute
import kotlinx.datetime.LocalDate

/** Le jour de [place], pour les écrans ouverts depuis la liste. `null` : pas encore reçu, ou [ApiProblem]. */
@Composable
internal fun JournalSession.shownDay(place: JournalPlace): Pair<JournalDay?, ApiProblem?> =
    readDay(place.dateOr(LocalHouseholdClock.current.local(currentMinute()).date))

@Composable
internal fun JournalSession.readDay(date: LocalDate): Pair<JournalDay?, ApiProblem?> {
    val answer = reader.read(JournalQuery.Day(date))
    return remember(answer.value) { answer.value?.let(JournalDay::of) } to answer.problem
}
