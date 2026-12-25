package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.journal.lane.AxisHour
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.days_short
import fr.candelaresi.serelina.ui.resources.trend_now
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.spokenTime
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Minuit porte le nom du jour qui commence, midi son heure. */
@Composable
internal fun hoursOf(from: Instant, now: Instant): List<AxisHour> {
    val clock = LocalHouseholdClock.current
    val days = stringArrayResource(Res.array.days_short)
    val first = clock.local(from).date
    val marks = List(3) { first.plus(it, DateTimeUnit.DAY) }.flatMap { day ->
        val midnight = day.atStartOfDayIn(clock.timeZone)
        val noon = midnight + 12.hours
        listOf(midnight to days.getOrElse(day.dayOfWeek.ordinal) { "" }.lowercase(), noon to spokenTime(clock.local(noon).time))
    }
    return marks.filter { it.first > from && it.first < now }.map { (at, text) -> AxisHour(text, ((at - from) / TemperaturePeriod).toFloat()) } +
        AxisHour(stringResource(Res.string.trend_now), 1f, strong = true)
}
