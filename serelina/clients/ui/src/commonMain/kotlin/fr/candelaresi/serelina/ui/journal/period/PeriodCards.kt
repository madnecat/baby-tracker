package fr.candelaresi.serelina.ui.journal.period

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLine
import fr.candelaresi.serelina.ui.components.CardLines
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.components.Counter
import fr.candelaresi.serelina.ui.components.Counters
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.journal.monday
import fr.candelaresi.serelina.ui.journal.monthTitle
import fr.candelaresi.serelina.ui.journal.weekText
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.month_diapers_per_day
import fr.candelaresi.serelina.ui.resources.month_feeds_per_day
import fr.candelaresi.serelina.ui.resources.month_less
import fr.candelaresi.serelina.ui.resources.month_longest_night
import fr.candelaresi.serelina.ui.resources.month_more
import fr.candelaresi.serelina.ui.resources.month_nothing
import fr.candelaresi.serelina.ui.resources.month_same
import fr.candelaresi.serelina.ui.resources.month_sleep_per_day
import fr.candelaresi.serelina.ui.resources.months_long
import fr.candelaresi.serelina.ui.resources.period_day_running
import fr.candelaresi.serelina.ui.resources.period_diapers_per_day
import fr.candelaresi.serelina.ui.resources.period_feeds_per_day
import fr.candelaresi.serelina.ui.resources.period_open_day
import fr.candelaresi.serelina.ui.resources.period_sleep_per_day
import fr.candelaresi.serelina.ui.resources.period_this_week
import fr.candelaresi.serelina.ui.resources.period_week
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.isLargeText
import fr.candelaresi.serelina.ui.time.dayAndLongMonth
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.longDate
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** « Cette semaine » (planche H3.3) : trois moyennes, quels que soient les types affichés. */
@Composable
internal fun WeekSummaryCard(week: JournalPeriod, monday: LocalDate, today: LocalDate, groups: List<JournalGroup>) = Card(Modifier.fillMaxWidth()) {
    CardHeader(stringResource(if (monday == today.monday) Res.string.period_this_week else Res.string.period_week)) { CardLabel(weekText(monday, short = true)) }
    val counters = JournalGroup.Measures.filter { it in groups }.map { group ->
        Counter(week.of(group)?.average?.let { measureText(group, it) } ?: NOTHING, stringResource(perDay(group)))
    }
    if (LocalScreenContext.current.window == WindowClass.Large || isLargeText) {
        // Dans la colonne étroite de droite, l'un sous l'autre (planche H9.11).
        counters.forEach { Counters(it) }
    } else Counters(*counters.toTypedArray())
}

private fun perDay(group: JournalGroup) = when (group) {
    JournalGroup.Sleep -> Res.string.period_sleep_per_day
    JournalGroup.Feeds -> Res.string.period_feeds_per_day
    else -> Res.string.period_diapers_per_day
}

/** Le jour choisi, et comment l'ouvrir (planches H9.11 et H9.12). */
@Composable
internal fun DayCard(week: JournalPeriod?, date: LocalDate, today: LocalDate, groups: List<JournalGroup>, onOpen: () -> Unit) = Card(Modifier.fillMaxWidth(), onOpen) {
    CardHeader(longDate(date, short = true)) { CardLink(stringResource(Res.string.period_open_day)) }
    CardLines(JournalGroup.Measures.filter { it in groups }.map { group -> CardLine(stringResource(group.label), measureText(group, week?.of(group)?.get(date))) })
    if (date == today) CardLabel(stringResource(Res.string.period_day_running))
}

/** Le mois en une moyenne, comparée à celle d'avant, sans verdict (planche H3.4). */
@Composable
internal fun MonthSummaryCard(period: JournalPeriod, month: LocalDate, measure: JournalGroup) = Card(Modifier.fillMaxWidth()) {
    CardHeader(monthTitle(month)) { CardLabel(stringResource(measure.label).lowercase()) }
    val average = period.of(measure)?.average ?: return@Card CardHint(stringResource(Res.string.month_nothing))
    FlowRow(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
        Text(measureText(measure, average), Modifier.alignByBaseline(), style = Serelina.type.figure)
        Text(stringResource(perDayInMonth(measure)), Modifier.alignByBaseline(), color = Serelina.colors.text2, style = Serelina.type.body)
    }
    val notes = listOfNotNull(
        period.previousAverage?.let { comparison(measure, average, it, month.minus(1, DateTimeUnit.MONTH)) },
        period.longestNight?.let { stringResource(Res.string.month_longest_night, durationText(it.minutes.minutes), dayAndLongMonth(it.date)) },
    )
    // Dans la colonne étroite de droite, l'une sous l'autre (planche H9.12).
    if (LocalScreenContext.current.window == WindowClass.Large) notes.forEach { CardLabel(it) }
    else if (notes.isNotEmpty()) CardLabel(notes.joinToString(SEPARATOR))
}

private fun perDayInMonth(group: JournalGroup) = when (group) {
    JournalGroup.Sleep -> Res.string.month_sleep_per_day
    JournalGroup.Feeds -> Res.string.month_feeds_per_day
    else -> Res.string.month_diapers_per_day
}

/** « + 40 min par rapport à octobre », « comme en octobre » quand l'écart ne se verrait pas. */
@Composable
private fun comparison(measure: JournalGroup, average: Double, before: Double, month: LocalDate): String {
    val name = stringArrayResource(Res.array.months_long).getOrElse(month.month.ordinal) { "" }
    val gap = average - before
    // Ce qui s'écrit : à la minute pour le sommeil, au dixième pour un nombre.
    val shown = if (measure == JournalGroup.Sleep) abs(gap).roundToInt() else (abs(gap) * 10).roundToInt()
    if (shown == 0) return stringResource(Res.string.month_same, name)
    return stringResource(if (gap > 0) Res.string.month_more else Res.string.month_less, measureText(measure, abs(gap)), name)
}
