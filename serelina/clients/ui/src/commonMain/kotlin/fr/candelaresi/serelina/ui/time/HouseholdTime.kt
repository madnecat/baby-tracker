package fr.candelaresi.serelina.ui.time

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.day_first
import fr.candelaresi.serelina.ui.resources.days_in_sentence
import fr.candelaresi.serelina.ui.resources.days_long
import fr.candelaresi.serelina.ui.resources.months_long
import fr.candelaresi.serelina.ui.resources.months_short
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Le fuseau de cet appareil (`Europe/Paris`), que reçoit un foyer à sa création. */
internal expect fun deviceTimeZone(): String

/** Le serveur ne garde qu'un fuseau de région, qui suit les heures d'été : ni `UTC`, ni un décalage fixe. */
internal fun isRegion(timeZone: String) = '/' in timeZone && !timeZone.startsWith("Etc/") && !timeZone.startsWith("SystemV/")

/** Les fuseaux connus : ceux du téléphone. Le web n'en fournit pas à Kotlin, l'app web embarque donc les siens. */
internal expect val timeZones: TimeZoneContext

/** Le jour qu'il est dans le foyer : ses dates se jugent dans son fuseau, pas dans celui du téléphone (api.md, « Format »). */
internal fun householdToday(timeZone: String, clock: Clock = Clock.System): LocalDate = clock.todayIn(timeZones.get(timeZone))

/** « 1er », « 2 ». [first] : le premier du mois, selon la langue. */
private fun dayNumber(date: LocalDate, first: String) = if (date.day == 1) first else "${date.day}"

/** « 2 sept. 2026 », selon la langue. */
@Composable
internal fun shortDate(date: LocalDate): String = shortDateFormat()(date)

/** La mise en forme elle-même, pour une liste de dates : la lire une fois, puis l'appliquer à chacune. */
@Composable
internal fun shortDateFormat(): (LocalDate) -> String {
    val months = stringArrayResource(Res.array.months_short)
    val first = stringResource(Res.string.day_first)
    return { "${dayNumber(it, first)} ${months.getOrElse(it.month.ordinal) { "" }} ${it.year}" }
}

/**
 * « Mercredi 2 septembre », au-dessus du titre d'un écran. [short] : « Mercredi 2 sept. » (téléphone). [inSentence] :
 * sans majuscule, après un prénom.
 */
@Composable
internal fun longDate(date: LocalDate, short: Boolean = false, inSentence: Boolean = false): String {
    val days = stringArrayResource(if (inSentence) Res.array.days_in_sentence else Res.array.days_long)
    val months = stringArrayResource(if (short) Res.array.months_short else Res.array.months_long)
    // Les tableaux se chargent : le temps d'une image, ils sont vides.
    val day = days.getOrNull(date.dayOfWeek.ordinal) ?: return ""
    return "$day ${dayNumber(date, stringResource(Res.string.day_first))} ${months.getOrElse(date.month.ordinal) { "" }}"
}

/** « 15 juillet », dans une phrase : un mois abrégé y mettrait un point au milieu, ou deux à la fin. */
@Composable
internal fun dayAndLongMonth(date: LocalDate): String =
    "${dayNumber(date, stringResource(Res.string.day_first))} ${stringArrayResource(Res.array.months_long).getOrElse(date.month.ordinal) { "" }}"

/** « 15 juil. », sans le jour ni l'année. */
@Composable
internal fun dayAndMonth(date: LocalDate): String =
    "${dayNumber(date, stringResource(Res.string.day_first))} ${stringArrayResource(Res.array.months_short).getOrElse(date.month.ordinal) { "" }}"

/** « jeudi », pour un jour de la semaine qui vient. */
@Composable
internal fun weekday(date: LocalDate): String = stringArrayResource(Res.array.days_in_sentence).getOrElse(date.dayOfWeek.ordinal) { "" }
