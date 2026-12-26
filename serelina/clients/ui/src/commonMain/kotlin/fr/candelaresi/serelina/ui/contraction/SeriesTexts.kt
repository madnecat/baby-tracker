package fr.candelaresi.serelina.ui.contraction

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.ContractionSeriesResponse
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.child_today
import fr.candelaresi.serelina.ui.resources.child_yesterday
import fr.candelaresi.serelina.ui.resources.length_change
import fr.candelaresi.serelina.ui.resources.length_one
import fr.candelaresi.serelina.ui.resources.series_gap_change
import fr.candelaresi.serelina.ui.resources.series_gap_one
import fr.candelaresi.serelina.ui.resources.series_length_change
import fr.candelaresi.serelina.ui.resources.series_length_one
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.longDate
import fr.candelaresi.serelina.ui.time.weekday
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.stringResource

// Une série, en mots. Des faits, jamais un verdict.

/** « Écart passé de 11 à 5 min · durée de 40 s à 1 min ». */
@Composable
internal fun summaryText(series: ContractionSeriesResponse): String = listOfNotNull(
    series.gaps?.let { spanText(it.gapChange(), Res.string.series_gap_one, Res.string.series_gap_change) },
    series.durations?.let { spanText(it.lengthChange(), Res.string.series_length_one, Res.string.series_length_change) },
).joinToString(SEPARATOR).replaceFirstChar { it.uppercase() }

/** « durée 40 s → 1 min ». */
@Composable
internal fun lengthText(series: ContractionSeriesResponse) = series.durations?.let { spanText(it.lengthChange(), Res.string.length_one, Res.string.length_change) }

/** « Hier · 21:15 → 22:30 », « Lundi · … », « Mardi 2 déc. · … ». */
@Composable
internal fun periodText(series: ContractionSeriesResponse): String {
    val clock = LocalHouseholdClock.current
    val start = series.start
    val end = series.end ?: start
    val date = clock.local(start).date
    val day = when (date.daysUntil(clock.today())) {
        0 -> stringResource(Res.string.child_today)
        1 -> stringResource(Res.string.child_yesterday)
        in 2..6 -> weekday(date).replaceFirstChar { it.uppercase() }
        else -> longDate(date, short = true)
    }
    return "$day$SEPARATOR${listTime(start)} → ${listTime(end)}"
}
