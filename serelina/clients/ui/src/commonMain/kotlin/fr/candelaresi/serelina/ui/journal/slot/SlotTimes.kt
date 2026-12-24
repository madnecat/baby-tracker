package fr.candelaresi.serelina.ui.journal.slot

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.Wheel
import fr.candelaresi.serelina.ui.components.WheelMargin
import fr.candelaresi.serelina.ui.components.insetSurface
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.journal.lane.SlotStep
import fr.candelaresi.serelina.ui.journal.lane.rounded
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.entry_time
import fr.candelaresi.serelina.ui.resources.slot_end
import fr.candelaresi.serelina.ui.resources.slot_running
import fr.candelaresi.serelina.ui.resources.slot_start
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.dayAndMonth
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Ce que la roue propose de part et d'autre de l'heure choisie. */
private val WheelReach = 12.hours

/** Début et fin, côte à côte (planche H3.6). Toucher une heure ouvre sa roue : le même réglage, sans la frise. [day] : le jour affiché. */
@Composable
internal fun SlotTimes(slot: Slot, day: LocalDate, now: Instant, onChange: (Slot) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    var open by rememberSaveable { mutableStateOf<Edge?>(null) }
    val startName = stringResource(if (slot.single) Res.string.entry_time else Res.string.slot_start)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        TimeBox(startName, slot.start, day, open == Edge.Start) { open = Edge.Start.takeIf { open != it } }
        if (slot.end != null) TimeBox(stringResource(Res.string.slot_end), slot.end, day, open == Edge.End) { open = Edge.End.takeIf { open != it } }
        if (slot.running) TimeBox(stringResource(Res.string.slot_end), null, day, open = false, onClick = null)
    }
    Appearing(open?.takeIf { it == Edge.Start || slot.end != null }) { edge ->
        val time = if (edge == Edge.Start) slot.start else slot.end ?: return@Appearing
        // Fixée à l'ouverture : les heures ne glissent pas sous le doigt. Une par côté.
        val times = remember(edge) { wheelTimes(time, now) }
        val clock = LocalHouseholdClock.current
        Wheel(
            times.map { listTime(it) + clock.local(it).date.let { date -> if (date == day) "" else SEPARATOR + dayAndMonth(date) } },
            ((time - times.first()) / SlotStep).roundToInt().coerceIn(times.indices),
            { index -> if (open == edge) onChange(if (edge == Edge.Start) slot.startingAt(times[index], now) else slot.endingAt(times[index], now)) },
            if (edge == Edge.Start) startName else stringResource(Res.string.slot_end),
            Modifier.padding(horizontal = WheelMargin),
        )
    }
}

private enum class Edge { Start, End }

private fun wheelTimes(around: Instant, now: Instant): List<Instant> {
    val middle = around.rounded()
    val reach = (WheelReach / SlotStep).toInt()
    return (-reach..reach).map { middle + SlotStep * it }.filter { it <= now }.ifEmpty { listOf(middle) }
}

/** [time] : `null` pour un minuteur, qui n'a pas de fin. */
@Composable
private fun RowScope.TimeBox(name: String, time: Instant?, day: LocalDate, open: Boolean, onClick: (() -> Unit)?) =
    Column(Modifier.weight(1f).clip(Shapes.field).then(if (onClick == null) Modifier.semantics(mergeDescendants = true) {} else Modifier.clickable(role = Role.Button, onClick = onClick)), Arrangement.spacedBy(3.dp)) {
        val date = time?.let { LocalHouseholdClock.current.local(it).date }
        CardLabel(if (date == null || date == day) name else name + SEPARATOR + dayAndMonth(date))
        Box(
            Modifier.fillMaxWidth().heightIn(min = Sizes.touch).insetSurface(Shapes.field)
                .then(if (open) Modifier.border(Sizes.focusLine, Serelina.colors.text, Shapes.field) else Modifier),
            Alignment.Center,
        ) {
            if (time != null) Text(listTime(time), style = Serelina.type.timerBar)
            else Text(stringResource(Res.string.slot_running), color = Serelina.colors.text2, style = Serelina.type.body)
        }
    }
