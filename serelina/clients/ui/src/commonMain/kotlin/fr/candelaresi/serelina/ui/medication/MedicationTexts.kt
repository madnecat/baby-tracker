package fr.candelaresi.serelina.ui.medication

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.medicationName
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.age_days
import fr.candelaresi.serelina.ui.resources.day_on
import fr.candelaresi.serelina.ui.resources.day_today_at
import fr.candelaresi.serelina.ui.resources.day_tomorrow
import fr.candelaresi.serelina.ui.resources.day_tomorrow_at
import fr.candelaresi.serelina.ui.resources.day_yesterday_at
import fr.candelaresi.serelina.ui.resources.medication_advice
import fr.candelaresi.serelina.ui.resources.rule_daily
import fr.candelaresi.serelina.ui.resources.rule_every
import fr.candelaresi.serelina.ui.resources.rule_every_days
import fr.candelaresi.serelina.ui.resources.rule_max
import fr.candelaresi.serelina.ui.resources.rule_on_demand
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.dayAndLongMonth
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Le nom d'une fiche, traduit s'il est suggéré. */
internal val MedicationResponse.shownName: String @Composable get() = medicationName(name, presetKey)

/** « toutes les 6 h · 4 par 24 h », « 1 fois par jour », « à la demande ». */
@Composable
internal fun ruleText(medication: MedicationResponse): String = when {
    medication.daily -> stringResource(Res.string.rule_daily)
    medication.intervalMinutes == null && medication.maxDosesPer24h == null -> stringResource(Res.string.rule_on_demand)
    else -> listOfNotNull(
        medication.intervalMinutes?.let { stringResource(if (inDays(it)) Res.string.rule_every_days else Res.string.rule_every, intervalText(it)) },
        medication.maxDosesPer24h?.let { stringResource(Res.string.rule_max, it) },
    ).joinToString(SEPARATOR)
}

/** Un écart entre deux prises : « 6 h », « 36 h », « 7 jours ». */
@Composable
internal fun intervalText(minutes: Int): String {
    val days = minutes / MINUTES_PER_DAY
    return if (inDays(minutes)) pluralStringResource(Res.plurals.age_days, days, days) else durationText(minutes.minutes)
}

/** Jusqu'à deux jours, un écart se dit en heures. */
private fun inDays(minutes: Int) = minutes % MINUTES_PER_DAY == 0 && minutes > 2 * MINUTES_PER_DAY

internal const val MINUTES_PER_DAY = 24 * 60

/**
 * Une heure, avec le jour quand ce n'est pas aujourd'hui : « 15:31 », « demain à 07:00 », « le 4 janvier ». [inSentence] :
 * « à 15:31 », après un verbe.
 */
@Composable
internal fun dayTime(time: Instant, now: Instant, inSentence: Boolean = false): String {
    val clock = LocalHouseholdClock.current
    val day = clock.local(time).date
    return when (clock.local(now).date.daysUntil(day)) {
        0 -> if (inSentence) stringResource(Res.string.day_today_at, listTime(time)) else listTime(time)
        1 -> stringResource(Res.string.day_tomorrow_at, listTime(time))
        -1 -> stringResource(Res.string.day_yesterday_at, listTime(time))
        else -> stringResource(Res.string.day_on, dayAndLongMonth(day))
    }
}

/** Quand la prochaine dose est possible : « 12:30 », ou « demain » quand c'est une fois par jour, sans heure à attendre. */
@Composable
internal fun nextDoseText(medication: MedicationResponse, next: Instant, now: Instant): String {
    val clock = LocalHouseholdClock.current
    val tomorrow = clock.local(now).date.daysUntil(clock.local(next).date) == 1
    return if (medication.daily && tomorrow) stringResource(Res.string.day_tomorrow) else dayTime(next, now)
}

/** La mention de toutes les feuilles de médicament. */
@Composable
internal fun adviceText(): String = stringResource(Res.string.medication_advice)
