package fr.candelaresi.serelina.ui.journal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.currentMinute
import kotlinx.datetime.LocalDate

/** Le jour de [place], pour les écrans ouverts depuis la liste. Passé minuit, ils restent sur le jour où ils se sont ouverts. */
@Composable
internal fun JournalSession.shownDay(place: JournalPlace): Resource<JournalDay> {
    val today = LocalHouseholdClock.current.local(currentMinute()).date
    val opened = rememberSaveable { "$today" }
    return readDay(place.dateOr(LocalDate.parse(opened)))
}

@Composable
internal fun JournalSession.readDay(date: LocalDate): Resource<JournalDay> {
    val answer = reader.read(JournalQuery.Day(date))
    return Resource(remember(answer.value) { answer.value?.let(JournalDay::of) }, answer.problem)
}
