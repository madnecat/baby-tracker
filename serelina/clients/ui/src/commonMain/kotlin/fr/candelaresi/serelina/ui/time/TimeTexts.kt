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
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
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
internal fun preciseDurationText(duration: Duration): String = duration.precisely { resource, args -> stringResource(resource, *args) }

/** Le même texte, hors de tout écran : pour l'écran verrouillé. */
internal suspend fun loadPreciseDuration(duration: Duration): String = duration.precisely { resource, args -> getString(resource, *args) }

/** `inline` : [text] peut être `@Composable` ou `suspend`, comme l'appelant. */
private inline fun Duration.precisely(text: (StringResource, Array<Any>) -> String): String = toComponents { minutes, seconds, _ ->
    when {
        minutes == 0L -> text(Res.string.duration_seconds, arrayOf(seconds))
        seconds == 0 -> text(Res.string.duration_minutes, arrayOf(minutes))
        else -> text(Res.string.duration_minutes_seconds, arrayOf(minutes, twoDigits(seconds)))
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
    if (time.minute == 0) stringResource(Res.string.spoken_hour, time.hour)
    else stringResource(Res.string.spoken_time, time.hour.toString(), twoDigits(time.minute))

/** L'heure dans une liste ou une précision : « 12:40 ». Deux chiffres, pour que les lignes s'alignent. */
internal fun listTime(time: LocalTime): String = "${twoDigits(time.hour)}:${twoDigits(time.minute)}"

@Composable
internal fun listTime(instant: Instant): String = listTime(LocalHouseholdClock.current.local(instant).time)

@Composable
internal fun spokenTime(instant: Instant): String = spokenTime(LocalHouseholdClock.current.local(instant).time)

/** « 2 déc. », et l'année quand ce n'est pas celle-ci. */
@Composable
internal fun dayText(date: LocalDate, today: LocalDate = LocalHouseholdClock.current.today()): String = if (date.year == today.year) dayAndMonth(date) else shortDate(date)
