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
import fr.candelaresi.serelina.ui.resources.slot_length
import fr.candelaresi.serelina.ui.resources.slot_running
import fr.candelaresi.serelina.ui.resources.slot_start
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.dayAndMonth
import fr.candelaresi.serelina.ui.time.listTime
import fr.candelaresi.serelina.ui.time.preciseDurationText
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

/** Ce que la roue propose de part et d'autre de l'heure choisie. À la minute, moins loin : la liste serait trop longue. */
private val Slot.wheelReach get() = if (step == SlotStep) 12.hours else 3.hours

/** Les durées d'une contraction : à 5 s près jusqu'à 5 min, puis à la minute pour raccourcir celle qu'on a oublié d'arrêter. */
private val FineLengths = (1..60).map { 5.seconds * it }

/**
 * Début et fin, côte à côte (planche H3.6) ; pour une contraction, début et durée. Toucher une case ouvre sa roue : le même
 * réglage, sans la frise. [day] : le jour affiché.
 */
@Composable
internal fun SlotTimes(slot: Slot, day: LocalDate, now: Instant, onChange: (Slot) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    var open by rememberSaveable { mutableStateOf<Edge?>(null) }
    val toggle = { edge: Edge -> open = edge.takeIf { open != it } }
    val startName = stringResource(if (slot.single) Res.string.entry_time else Res.string.slot_start)
    val second = if (slot.byLength) Edge.Length else Edge.End
    val secondName = stringResource(if (slot.byLength) Res.string.slot_length else Res.string.slot_end)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        TimeBox(startName, slot.start, day, open == Edge.Start) { toggle(Edge.Start) }
        if (slot.end != null) {
            if (slot.byLength) ValueBox(secondName, preciseDurationText(slot.end - slot.start), open == second) { toggle(second) }
            else TimeBox(secondName, slot.end, day, open == second) { toggle(second) }
        }
        if (slot.running) ValueBox(secondName, null, open = false, onClick = null)
    }
    Appearing(open?.takeIf { it == Edge.Start || slot.end != null }) { edge ->
        val name = if (edge == Edge.Start) startName else secondName
        when (edge) {
            Edge.Start -> TimeWheel(edge, slot.start, slot, day, now, name) { if (open == edge) onChange(if (slot.byLength) slot.movedTo(it, now) else slot.startingAt(it, now)) }
            Edge.End -> TimeWheel(edge, slot.end ?: return@Appearing, slot, day, now, name) { if (open == edge) onChange(slot.endingAt(it, now)) }
            Edge.Length -> LengthWheel((slot.end ?: return@Appearing) - slot.start, name) { if (open == edge) onChange(slot.lasting(it, now)) }
        }
    }
}

private enum class Edge { Start, End, Length }

@Composable
private fun TimeWheel(edge: Edge, time: Instant, slot: Slot, day: LocalDate, now: Instant, name: String, onTime: (Instant) -> Unit) {
    // Fixée à l'ouverture : les heures ne glissent pas sous le doigt. Une par côté.
    val times = remember(edge) { slot.wheelTimes(time, now) }
    val clock = LocalHouseholdClock.current
    Wheel(
        times.map { listTime(it) + clock.local(it).date.let { date -> if (date == day) "" else SEPARATOR + dayAndMonth(date) } },
        ((time - times.first()) / slot.step).roundToInt().coerceIn(times.indices),
        { onTime(times[it]) },
        name,
        Modifier.padding(horizontal = WheelMargin),
    )
}

@Composable
private fun LengthWheel(length: Duration, name: String, onLength: (Duration) -> Unit) {
    // Sa vraie durée d'abord, à la seconde : ouvrir la roue ne la change pas.
    val lengths = remember { (FineLengths + (6..length.inWholeMinutes.toInt()).map { it.minutes } + length).distinct().sorted() }
    Wheel(
        lengths.map { preciseDurationText(it) },
        lengths.indices.minBy { (lengths[it] - length).absoluteValue },
        { onLength(lengths[it]) },
        name,
        Modifier.padding(horizontal = WheelMargin),
    )
}

private fun Slot.wheelTimes(around: Instant, now: Instant): List<Instant> {
    val middle = if (step == SlotStep) around.rounded() else around
    val reach = (wheelReach / step).toInt()
    // Une contraction garde sa durée : elle ne peut pas commencer plus tard que ce qui la ferait finir après maintenant.
    val latest = if (byLength && end != null) now - (end - start) else now
    return (-reach..reach).map { middle + step * it }.filter { it <= latest }.ifEmpty { listOf(middle) }
}

@Composable
private fun RowScope.TimeBox(name: String, time: Instant, day: LocalDate, open: Boolean, onClick: () -> Unit) {
    val date = LocalHouseholdClock.current.local(time).date
    ValueBox(if (date == day) name else name + SEPARATOR + dayAndMonth(date), listTime(time), open, onClick)
}

/** [value] : `null` pour un minuteur, qui n'a pas de fin. */
@Composable
private fun RowScope.ValueBox(name: String, value: String?, open: Boolean, onClick: (() -> Unit)?) =
    Column(Modifier.weight(1f).clip(Shapes.field).then(if (onClick == null) Modifier.semantics(mergeDescendants = true) {} else Modifier.clickable(role = Role.Button, onClick = onClick)), Arrangement.spacedBy(3.dp)) {
        CardLabel(name)
        Box(
            Modifier.fillMaxWidth().heightIn(min = Sizes.touch).insetSurface(Shapes.field)
                .then(if (open) Modifier.border(Sizes.focusLine, Serelina.colors.text, Shapes.field) else Modifier),
            Alignment.Center,
        ) {
            if (value != null) Text(value, style = Serelina.type.timerBar)
            else Text(stringResource(Res.string.slot_running), color = Serelina.colors.text2, style = Serelina.type.body)
        }
    }
