package fr.candelaresi.serelina.ui.journal

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.journal_range
import fr.candelaresi.serelina.ui.resources.journal_today
import fr.candelaresi.serelina.ui.resources.months_title
import fr.candelaresi.serelina.ui.time.dayAndLongMonth
import fr.candelaresi.serelina.ui.time.dayAndMonth
import fr.candelaresi.serelina.ui.time.longDate
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** « Aujourd'hui · mardi 2 déc. », « 1 – 7 décembre », « Novembre 2026 ». */
@Composable
internal fun placeTitle(place: JournalPlace, today: LocalDate): String {
    val date = place.dateOr(today)
    return when (place.zoom) {
        JournalZoom.Day -> if (date == today) stringResource(Res.string.journal_today, longDate(date, short = true, inSentence = true)) else longDate(date, short = true) + yearOf(date, today)
        JournalZoom.Week -> weekText(date.monday, short = false) + yearOf(date.monday, today)
        JournalZoom.Month -> monthTitle(date)
    }
}

/** L'année, seulement si ce n'est pas celle en cours. */
private fun yearOf(date: LocalDate, today: LocalDate) = if (date.year == today.year) "" else " ${date.year}"

/** « 1 – 7 décembre », « 29 nov. – 5 déc. ». [short] : « 1 – 7 déc. ». */
@Composable
internal fun weekText(monday: LocalDate, short: Boolean): String {
    val sunday = monday.plus(6, DateTimeUnit.DAY)
    return when {
        monday.month != sunday.month -> stringResource(Res.string.journal_range, dayAndMonth(monday), dayAndMonth(sunday))
        short -> stringResource(Res.string.journal_range, "${monday.day}", dayAndMonth(sunday))
        else -> stringResource(Res.string.journal_range, "${monday.day}", dayAndLongMonth(sunday))
    }
}

/** « Novembre 2026 ». */
@Composable
internal fun monthTitle(date: LocalDate): String = "${stringArrayResource(Res.array.months_title).getOrElse(date.month.ordinal) { "" }} ${date.year}"
