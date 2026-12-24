package fr.candelaresi.serelina.ui.journal.entry

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.SplitRow
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.firstSide
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.location
import fr.candelaresi.serelina.ui.event.pauseTime
import fr.candelaresi.serelina.ui.event.sidesGiven
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.timeOn
import fr.candelaresi.serelina.ui.journal.day.LastingKinds
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.entry_first_side
import fr.candelaresi.serelina.ui.resources.entry_hours
import fr.candelaresi.serelina.ui.resources.entry_location
import fr.candelaresi.serelina.ui.resources.entry_noted
import fr.candelaresi.serelina.ui.resources.entry_noted_by
import fr.candelaresi.serelina.ui.resources.entry_pauses
import fr.candelaresi.serelina.ui.resources.entry_sides
import fr.candelaresi.serelina.ui.resources.entry_time
import fr.candelaresi.serelina.ui.resources.night_range
import fr.candelaresi.serelina.ui.resources.slot_running
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.dayAndMonth
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.time.Duration
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

/** « Tétée · 27 min », et qui l'a notée (planche H3.5). */
@Composable
internal fun EntryHeading(title: String, event: EventResponse, author: String?) = Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
    Row(Modifier.semantics { heading() }, Arrangement.spacedBy(Space.m), Alignment.CenterVertically) {
        event.kind?.let { Icon(it.icon, label = null, size = 22.dp) }
        Text(title, style = Serelina.type.sheetTitle)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
        val written = Instant.parse(event.createdAt)
        val time = dayTimeText(written, unlessOn = event.end ?: event.start)
        if (author != null) Avatar(author, size = AvatarSize.Author)
        Text(
            if (author == null) stringResource(Res.string.entry_noted, time) else stringResource(Res.string.entry_noted_by, author, time),
            color = Serelina.colors.text2,
            style = Serelina.type.label,
        )
    }
}

/** « 14:32 », ou « 3 déc. 9:10 » si c'est un autre jour que [unlessOn]. */
@Composable
private fun dayTimeText(time: Instant, unlessOn: Instant): String {
    val clock = LocalHouseholdClock.current
    val date = clock.local(time).date
    return if (date == clock.local(unlessOn).date) listTime(time) else "${dayAndMonth(date)} ${listTime(time)}"
}

/** Ce qui se lit sans se changer ici : les heures, les pauses, les côtés, le lieu. */
@Composable
internal fun EntryFacts(event: EventResponse) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    Column {
        val lasts = event.kind in LastingKinds
        Fact(stringResource(if (lasts) Res.string.entry_hours else Res.string.entry_time), hoursText(event, lasts))
        if (event.pauseTime > Duration.ZERO) Fact(stringResource(Res.string.entry_pauses), durationText(event.pauseTime))
        event.location?.let { Fact(stringResource(Res.string.entry_location), it) }
    }
    if (event.kind == EventKind.Breastfeeding && event.end != null) Sides(event)
}

/** « 14:02 → 14:32 ». D'un jour à l'autre, avec le jour. */
@Composable
private fun hoursText(event: EventResponse, lasts: Boolean): String {
    val end = event.end
    if (!lasts) return listTime(event.start)
    if (end == null) return stringResource(Res.string.night_range, listTime(event.start), stringResource(Res.string.slot_running))
    return stringResource(Res.string.night_range, dayTimeText(event.start, unlessOn = end), listTime(end))
}

@Composable
private fun Fact(name: String, value: String) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    Box(Modifier.fillMaxWidth().heightIn(min = 47.dp).padding(vertical = Space.s), Alignment.Center) {
        SplitRow(
            start = { Text(name, it, color = Serelina.colors.text2, style = Serelina.type.body) },
            end = { Text(value, style = Serelina.type.body) },
        )
    }
    ListDivider()
}

/** « Gauche 15 min  Droite 12 min ». Une ancienne tétée dit seulement par où elle a commencé. */
@Composable
private fun Sides(event: EventResponse) {
    val given = event.sidesGiven
    val first = event.firstSide
    if (given.isEmpty() && first == null) return
    Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
        GroupName(stringResource(Res.string.entry_sides))
        if (given.isEmpty() && first != null) {
            Text(stringResource(Res.string.entry_first_side, stringResource(first.label)), color = Serelina.colors.text2, style = Serelina.type.label)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
            Side.entries.filter { it in given }.sortedByDescending { it == first }.forEach {
                Row(
                    Modifier.border(Sizes.hairline, Serelina.colors.line, Shapes.field).padding(horizontal = 14.dp, vertical = 9.dp).semantics(mergeDescendants = true) {},
                    Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(it.tile), color = Serelina.colors.text2, style = Serelina.type.body)
                    Text(durationText(event.timeOn(it, event.end ?: event.start)), style = Serelina.type.button)
                }
            }
        }
    }
}
