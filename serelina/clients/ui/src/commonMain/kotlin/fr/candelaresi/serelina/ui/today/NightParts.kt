package fr.candelaresi.serelina.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.NightSummaryCard
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.TimerText
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.eventDetail
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.paused
import fr.candelaresi.serelina.ui.event.sidesText
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.timerTitle
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.night_asleep
import fr.candelaresi.serelina.ui.resources.night_last_bottle
import fr.candelaresi.serelina.ui.resources.night_last_breastfeed
import fr.candelaresi.serelina.ui.resources.night_next_side
import fr.candelaresi.serelina.ui.resources.night_no_sleep
import fr.candelaresi.serelina.ui.resources.night_since
import fr.candelaresi.serelina.ui.resources.night_sleep
import fr.candelaresi.serelina.ui.resources.night_tonight
import fr.candelaresi.serelina.ui.resources.night_wakings
import fr.candelaresi.serelina.ui.resources.timer_sides_long
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.agoText
import fr.candelaresi.serelina.ui.time.chronoText
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.today.cards.asleepAt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

// Les textes de l'écran de nuit, plus gros que ceux des cartes (planches H1.5 et H1.15 à H1.17).

/** « Dernière tétée », « il y a 2 h 40 », « gauche · 14 min ». */
@Composable
internal fun LastFeed(feed: EventResponse, now: Instant) =
    NightBlock(lastFeedLabel(feed), agoText(feed.end ?: feed.start, now), eventDetail(feed))

/** Le minuteur : le chrono en très grand, ou « depuis 1 h 20 » pour un sommeil, qu'on ne suit pas à la seconde. */
@Composable
internal fun NightTimer(name: String, event: EventResponse, now: Instant) {
    if (event.kind == EventKind.Sleep) {
        val asleep = durationText((now - event.start).coerceAtLeast(Duration.ZERO))
        return NightBlock(stringResource(Res.string.night_asleep, name), stringResource(Res.string.night_since, asleep), asleepAt(event.start))
    }
    Column(Modifier.semantics(mergeDescendants = true) {}) {
        Text(timerTitle(event), color = Serelina.colors.text2, style = Serelina.type.body)
        TimerText(
            chronoText(event.chrono),
            Serelina.type.timer.copy(fontSize = 72.sp),
            if (event.paused) Serelina.colors.text3 else Serelina.colors.text,
        )
        if (event.kind == EventKind.Breastfeeding) {
            NightDetail(sidesText(event, Res.string.timer_sides_long))
        }
    }
}

/** Pendant un sommeil, la dernière tétée reste, en plus petit. */
@Composable
internal fun SmallLastFeed(feed: EventResponse, now: Instant) = Row(
    Modifier.semantics(mergeDescendants = true) {},
    Arrangement.spacedBy(Space.m),
    Alignment.CenterVertically,
) {
    feed.kind?.let { Icon(it.icon, label = null, size = 22.dp) }
    SmallBlock(lastFeedLabel(feed), listOfNotNull(agoText(feed.end ?: feed.start, now), eventDetail(feed)).joinToString(SEPARATOR))
}

/** « Prochaine : **droite** suggérée ». Une ampoule serait un conseil ; l'icône de la tétée dit seulement de quoi on parle. */
@Composable
internal fun SuggestedSide(side: Side) = Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
    Icon(EventKind.Breastfeeding.icon, label = null, size = 22.dp)
    val name = stringResource(side.label)
    val text = stringResource(Res.string.night_next_side, name)
    val start = text.indexOf(name)
    Text(
        buildAnnotatedString {
            append(text)
            addStyle(SpanStyle(fontWeight = FontWeight.SemiBold), start, start + name.length)
        },
        style = NightText,
    )
}

/** « 2 réveils · 5 h de sommeil ». */
@Composable
internal fun Tonight(night: NightSummaryCard) {
    val sleep = night.sleepMinutes.takeIf { it > 0 }?.let { stringResource(Res.string.night_sleep, durationText(it.minutes)) }
    val text = if (sleep == null) stringResource(Res.string.night_no_sleep)
    else listOf(pluralStringResource(Res.plurals.night_wakings, night.wakings, night.wakings), sleep).joinToString(SEPARATOR)
    SmallBlock(stringResource(Res.string.night_tonight), text)
}

private val NightText @Composable get() = Serelina.type.title.copy(fontWeight = FontWeight.Normal)

@Composable
private fun lastFeedLabel(feed: EventResponse): String =
    stringResource(if (feed.kind == EventKind.Bottle) Res.string.night_last_bottle else Res.string.night_last_breastfeed)

@Composable
private fun NightBlock(label: String, value: String, detail: String?) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    Text(label, color = Serelina.colors.text2, style = Serelina.type.body)
    Text(value, style = Serelina.type.screenTitle)
    if (detail != null) NightDetail(detail)
}

@Composable
private fun NightDetail(text: String) = Text(text, color = Serelina.colors.text2, style = NightText)

@Composable
private fun SmallBlock(label: String, value: String) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    Text(label, color = Serelina.colors.text2, style = Serelina.type.label)
    Text(value, style = NightText)
}
