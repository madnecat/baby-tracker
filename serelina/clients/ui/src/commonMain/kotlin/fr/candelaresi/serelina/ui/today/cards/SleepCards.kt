package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.contract.NextSleepCard
import fr.candelaresi.serelina.contract.NightSummaryCard
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardHeader
import fr.candelaresi.serelina.ui.components.CardHint
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.CardLink
import fr.candelaresi.serelina.ui.components.Counter
import fr.candelaresi.serelina.ui.components.Counters
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.around_time
import fr.candelaresi.serelina.ui.resources.count_diapers
import fr.candelaresi.serelina.ui.resources.count_feeds
import fr.candelaresi.serelina.ui.resources.count_medications
import fr.candelaresi.serelina.ui.resources.estimate
import fr.candelaresi.serelina.ui.resources.next_sleep
import fr.candelaresi.serelina.ui.resources.next_sleep_overdue
import fr.candelaresi.serelina.ui.resources.next_sleep_unknown
import fr.candelaresi.serelina.ui.resources.next_wake
import fr.candelaresi.serelina.ui.resources.next_wake_overdue
import fr.candelaresi.serelina.ui.resources.night_longest
import fr.candelaresi.serelina.ui.resources.night_no_sleep
import fr.candelaresi.serelina.ui.resources.night_range
import fr.candelaresi.serelina.ui.resources.night_range_yesterday
import fr.candelaresi.serelina.ui.resources.night_sleep
import fr.candelaresi.serelina.ui.resources.night_summary
import fr.candelaresi.serelina.ui.resources.night_wakings
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.spokenTime
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** Le résumé de la nuit, le matin (planche H1.1). */
@Composable
internal fun NightSummaryCard(night: NightSummaryCard, now: Instant, onOpen: (() -> Unit)?, modifier: Modifier = Modifier) = Card(modifier, onOpen) {
    CardHeader(stringResource(Res.string.night_summary)) { if (onOpen == null) CardLabel(nightRange(night, now)) else CardLink(nightRange(night, now)) }
    if (night.sleepMinutes > 0) {
        Text(stringResource(Res.string.night_sleep, durationText(night.sleepMinutes.minutes)), style = Serelina.type.figure)
        CardLabel(
            listOf(
                pluralStringResource(Res.plurals.night_wakings, night.wakings, night.wakings),
                stringResource(Res.string.night_longest, durationText(night.longestSleepMinutes.minutes)),
            ).joinToString(SEPARATOR),
        )
    } else {
        CardHint(stringResource(Res.string.night_no_sleep))
    }
    Counters(feeds(night.feeds), diapers(night.diapers), medications(night.medications))
}

/** « hier 19 h → 7 h ». */
@Composable
private fun nightRange(night: NightSummaryCard, now: Instant): String {
    val clock = LocalHouseholdClock.current
    val from = clock.local(Instant.parse(night.from))
    val yesterday = from.date != clock.local(now).date
    return stringResource(
        if (yesterday) Res.string.night_range_yesterday else Res.string.night_range,
        spokenTime(from.time),
        spokenTime(Instant.parse(night.to)),
    )
}

/** « Prochain sommeil », toujours une estimation (planches H1.1, H1.7 et H1.20). Pendant un sommeil, le réveil probable. */
@Composable
internal fun NextSleepCard(sleep: NextSleepCard, now: Instant, modifier: Modifier = Modifier) {
    val asleep = sleep.state == "asleep"
    // Le serveur recalcule quand il est lu ; entre deux lectures, l'heure annoncée peut passer.
    val point = sleep.point?.let(Instant::parse)
    val passed = sleep.state == "overdue" || sleep.pastTypical || sleep.to?.let(Instant::parse)?.let { it < now } ?: false
    val headline = when {
        sleep.state == "unknown" || point == null && !passed -> null
        passed -> stringResource(if (asleep) Res.string.next_wake_overdue else Res.string.next_sleep_overdue)
        else -> stringResource(Res.string.around_time, spokenTime(point!!))
    }
    Card(modifier.semantics(mergeDescendants = true) {}) {
        CardHeader(stringResource(if (asleep) Res.string.next_wake else Res.string.next_sleep)) { CardLabel(stringResource(Res.string.estimate)) }
        if (headline == null) return@Card CardHint(stringResource(Res.string.next_sleep_unknown))
        Text(headline, style = Serelina.type.figure)
        val since = if (asleep) sleep.asleepSince?.let { asleepAt(Instant.parse(it)) } else sleep.lastWakeAt?.let { awakeFor(Instant.parse(it), now) }
        if (since != null) CardLabel(since)
    }
}

@Composable
internal fun feeds(count: Int) = Counter("$count", pluralStringResource(Res.plurals.count_feeds, count))

@Composable
internal fun diapers(count: Int) = Counter("$count", pluralStringResource(Res.plurals.count_diapers, count))

@Composable
internal fun medications(count: Int) = Counter("$count", pluralStringResource(Res.plurals.count_medications, count))
