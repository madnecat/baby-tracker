package fr.candelaresi.serelina.ui.time

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ago
import fr.candelaresi.serelina.ui.resources.ago_days
import fr.candelaresi.serelina.ui.resources.ago_now
import fr.candelaresi.serelina.ui.resources.duration_hours
import fr.candelaresi.serelina.ui.resources.duration_hours_minutes
import fr.candelaresi.serelina.ui.resources.duration_minutes
import fr.candelaresi.serelina.ui.resources.duration_minutes_seconds
import fr.candelaresi.serelina.ui.resources.duration_seconds
import fr.candelaresi.serelina.ui.resources.spoken_hour
import fr.candelaresi.serelina.ui.resources.spoken_time
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// Les heures et les durées de toute l'app, selon la langue (design-system.md, § 2).

/** « 1 h 35 », « 5 h », « 40 min ». */
@Composable
internal fun durationText(duration: Duration): String = duration.toComponents { hours, minutes, _, _ ->
    when {
        hours == 0L -> stringResource(Res.string.duration_minutes, minutes)
        minutes == 0 -> stringResource(Res.string.duration_hours, hours)
        else -> stringResource(Res.string.duration_hours_minutes, hours, twoDigits(minutes))
    }
}

/** Une durée courte, à la seconde : « 5 min 30 », « 1 min », « 40 s ». */
@Composable
internal fun preciseDurationText(duration: Duration): String = duration.toComponents { minutes, seconds, _ ->
    when {
        minutes == 0L -> stringResource(Res.string.duration_seconds, seconds)
        seconds == 0 -> stringResource(Res.string.duration_minutes, minutes)
        else -> stringResource(Res.string.duration_minutes_seconds, minutes, twoDigits(seconds))
    }
}

/** « il y a 40 min », « il y a 3 jours », « à l'instant ». */
@Composable
internal fun agoText(instant: Instant, now: Instant): String {
    val elapsed = now - instant
    return when {
        elapsed < 1.minutes -> stringResource(Res.string.ago_now)
        elapsed < 1.days -> stringResource(Res.string.ago, durationText(elapsed))
        else -> elapsed.inWholeDays.toInt().let { pluralStringResource(Res.plurals.ago_days, it, it) }
    }
}

/** L'heure dans une phrase : « vers 14 h 20 », « 19 h ». */
@Composable
internal fun spokenTime(time: LocalTime): String =
    if (time.minute == 0) stringResource(Res.string.spoken_hour, time.hour) else spokenTimeWithMinutes(time)

/** L'heure qu'il est, en haut d'un écran : « 14 h 05 », et « 14 h 00 ». [twoDigitHour] : la nuit, « 03 h 12 » (planche H1.5). */
@Composable
internal fun spokenTimeWithMinutes(time: LocalTime, twoDigitHour: Boolean = false): String =
    stringResource(Res.string.spoken_time, if (twoDigitHour) twoDigits(time.hour) else time.hour.toString(), twoDigits(time.minute))

/** L'heure dans une liste ou une précision : « 12:40 ». Deux chiffres, pour que les lignes s'alignent. */
internal fun listTime(time: LocalTime): String = "${twoDigits(time.hour)}:${twoDigits(time.minute)}"

@Composable
internal fun listTime(instant: Instant): String = listTime(LocalHouseholdClock.current.local(instant).time)

@Composable
internal fun spokenTime(instant: Instant): String = spokenTime(LocalHouseholdClock.current.local(instant).time)
