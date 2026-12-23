package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.time.shortDateFormat
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus

/** Une date sur une roue, sans clavier : tous les jours de [range]. [label] : ce qu'on date, pour le lecteur d'écran. */
@Composable
internal fun DayWheel(day: LocalDate, range: ClosedRange<LocalDate>, label: String, modifier: Modifier = Modifier, onPick: (LocalDate) -> Unit) {
    val days = remember(range.start, range.endInclusive) { List(range.start.daysUntil(range.endInclusive) + 1) { range.start.plus(it, DateTimeUnit.DAY) } }
    val format = shortDateFormat()
    // La première date change quand les noms des mois sont chargés.
    val labels = remember(days, format(days.first())) { days.map(format) }
    Wheel(labels, days.first().daysUntil(day).coerceIn(days.indices), { onPick(days[it]) }, label, modifier.padding(horizontal = WheelMargin))
}
