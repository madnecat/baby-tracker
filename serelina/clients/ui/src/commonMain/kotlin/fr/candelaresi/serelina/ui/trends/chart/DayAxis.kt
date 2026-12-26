package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.journal.lane.AxisHour
import fr.candelaresi.serelina.ui.journal.lane.HourAxis
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.days_short
import fr.candelaresi.serelina.ui.resources.months_short
import fr.candelaresi.serelina.ui.resources.trend_today
import fr.candelaresi.serelina.ui.time.currentDay
import fr.candelaresi.serelina.ui.time.dayAndMonth
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Les jours sous un graphique : chacun sur une semaine, un par semaine sur un mois, puis le premier de chaque mois et celui où tout commence. */
@Composable
internal fun DayAxis(dates: List<LocalDate>, modifier: Modifier = Modifier) {
    val days = stringArrayResource(Res.array.days_short)
    val months = stringArrayResource(Res.array.months_short)
    fun month(date: LocalDate) = months.getOrElse(date.month.ordinal) { "" }
    val today = stringResource(Res.string.trend_today)
    // Passé minuit, en attendant les nouveaux chiffres, le dernier jour est hier.
    val last = dates.lastIndex.takeIf { dates.last() == currentDay() }
    val labels = labelledDays(dates).map { index ->
        val date = dates[index]
        val text = when {
            index == last -> today
            dates.size <= 7 -> days.getOrElse(date.dayOfWeek.ordinal) { "" }.lowercase()
            dates.size > 31 && date.day == 1 -> month(date)
            index == 0 || date.day <= 7 -> dayAndMonth(date)
            else -> "${date.day}"
        }
        AxisHour(text, (index + 0.5f) / dates.size, strong = index == last)
    }
    HourAxis(labels, modifier)
}

/** Les jours nommés sous le graphique, par leur place. Aujourd'hui, le dernier, l'est toujours. */
internal fun labelledDays(dates: List<LocalDate>): List<Int> = when {
    dates.size <= 7 -> dates.indices.toList()
    dates.size <= 31 -> dates.indices.filter { it % 7 == 0 && it != dates.lastIndex } + dates.lastIndex
    else -> {
        val months = dates.indices.filter { dates[it].day == 1 && it != dates.lastIndex }
        // Le premier jour aussi, quand les données commencent en cours de mois et que le mois suivant est assez loin.
        listOfNotNull(0.takeIf { it !in months && (months.firstOrNull() ?: dates.lastIndex) >= dates.size / 5 }) + months + dates.lastIndex
    }
}
