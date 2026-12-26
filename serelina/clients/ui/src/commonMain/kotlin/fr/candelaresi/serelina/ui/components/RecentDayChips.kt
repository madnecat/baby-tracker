package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.child_today
import fr.candelaresi.serelina.ui.resources.child_yesterday
import fr.candelaresi.serelina.ui.resources.log_other
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.stringResource

/** Un jour passé : « Aujourd'hui », « Hier », ou un autre sur la roue, pas avant [first]. [other] : la roue est ouverte. */
@Composable
internal fun RecentDayChips(title: String, day: LocalDate, other: Boolean, first: LocalDate, today: LocalDate, onPick: (LocalDate, other: Boolean) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    GroupName(title)
    val yesterday = today.minus(1, DateTimeUnit.DAY)
    val recent = listOf(today to Res.string.child_today, yesterday to Res.string.child_yesterday).filter { it.first >= first }
    Column {
        SingleChoiceChips(
            recent.map { stringResource(it.second) } + stringResource(Res.string.log_other),
            if (other) recent.size else recent.indexOfFirst { it.first == day }.takeIf { it >= 0 },
            { index -> onPick(recent.getOrNull(index)?.first ?: day, index == recent.size) },
        )
        Appearing(day.takeIf { other }) {
            DayWheel(it, first..today, title, Modifier.padding(top = Space.m)) { picked -> if (other) onPick(picked, true) }
        }
    }
}
