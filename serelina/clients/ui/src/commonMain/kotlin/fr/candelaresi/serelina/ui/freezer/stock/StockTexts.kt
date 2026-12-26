package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.flow.NotSavedNote
import fr.candelaresi.serelina.ui.growth.measureDay
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.age_days
import fr.candelaresi.serelina.ui.resources.age_months
import fr.candelaresi.serelina.ui.resources.history_discarded
import fr.candelaresi.serelina.ui.resources.history_discarded_on
import fr.candelaresi.serelina.ui.resources.history_expired_on
import fr.candelaresi.serelina.ui.resources.history_thawed_at
import fr.candelaresi.serelina.ui.resources.history_thawed_on
import fr.candelaresi.serelina.ui.resources.ic_circle_alert
import fr.candelaresi.serelina.ui.resources.stock_day_last
import fr.candelaresi.serelina.ui.resources.thaw_and
import fr.candelaresi.serelina.ui.resources.thaw_moved
import fr.candelaresi.serelina.ui.resources.thaw_reference
import fr.candelaresi.serelina.ui.resources.thawed_too_late
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.math.roundToInt
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** En dessous, une date limite se compte en jours. */
private const val DAYS_SHOWN = 30
private const val DAYS_PER_MONTH = 30.4f

internal val FreezerBagResponse.expiry: LocalDate get() = LocalDate.parse(expiresOn)

/** « dernier jour », « 4 jours », « 2 mois » : ce qu'il reste à une poche. */
@Composable
internal fun leftText(bag: FreezerBagResponse, today: LocalDate): String {
    val days = today.daysUntil(bag.expiry).coerceAtLeast(0)
    val months = (days / DAYS_PER_MONTH).roundToInt()
    return when {
        days == 0 -> stringResource(Res.string.stock_day_last)
        days <= DAYS_SHOWN -> pluralStringResource(Res.plurals.age_days, days, days)
        else -> pluralStringResource(Res.plurals.age_months, months, months)
    }
}

/** « décongelée à 9:12 », « jetée le 30 nov. ». Les poches jetées dans l'ancienne app n'ont pas de date. */
@Composable
internal fun historyText(bag: FreezerBagResponse, today: LocalDate): String {
    val at = bag.statusAt?.let(Instant::parse)
    val day = at?.let { LocalHouseholdClock.current.local(it).date }
    return when {
        bag.status == USED && at != null && day == today -> stringResource(Res.string.history_thawed_at, listTime(at))
        bag.status == USED && day != null -> stringResource(Res.string.history_thawed_on, measureDay(day, today))
        bag.status == DISCARDED -> if (day == null) stringResource(Res.string.history_discarded) else stringResource(Res.string.history_discarded_on, measureDay(day, today))
        else -> stringResource(Res.string.history_expired_on, measureDay(bag.expiry, today))
    }
}

/** « n°3 et n°4 », « n°3, n°4 et n°5 ». */
@Composable
internal fun referencesText(references: List<Int>): String {
    val names = references.map { stringResource(Res.string.thaw_reference, it) }
    return if (names.size < 2) names.firstOrNull().orEmpty() else stringResource(Res.string.thaw_and, names.dropLast(1).joinToString(", "), names.last())
}

/** Les refus propres au congélateur ; `null` : un échec ordinaire. */
@Composable
internal fun stockRefusal(problem: ApiProblem?): String? = when (problem.refusal) {
    ErrorCode.FREEZER_BAG_NOT_FROZEN -> stringResource(Res.string.thaw_moved)
    ErrorCode.FREEZER_UNDO_UNAVAILABLE -> stringResource(Res.string.thawed_too_late)
    else -> null
}

/** Pourquoi un changement du congélateur n'est pas passé. */
@Composable
internal fun StockProblemNote(problem: ApiProblem?) {
    val refusal = stockRefusal(problem)
    if (refusal == null) NotSavedNote(problem) else InfoNote(refusal, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, icon = Res.drawable.ic_circle_alert)
}
