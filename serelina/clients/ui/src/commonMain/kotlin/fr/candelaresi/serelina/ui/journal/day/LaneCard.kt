package fr.candelaresi.serelina.ui.journal.day

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.journal.JournalDay
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.journal.Lane
import fr.candelaresi.serelina.ui.journal.lane.AxisHour
import fr.candelaresi.serelina.ui.journal.lane.DaySpan
import fr.candelaresi.serelina.ui.journal.lane.HourAxis
import fr.candelaresi.serelina.ui.journal.lane.Mark
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.journal.lane.drawNow
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.axis_midnight
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import org.jetbrains.compose.resources.stringResource

private val LaneHeight = 22.dp
private val OutingHeight = 8.dp

/** La moitié de l'écart entre deux frises : chacune se touche jusqu'à sa voisine. */
private val HalfGap = 4.dp

/** Ce que font les frises. [onOpen] : toucher une saisie. [onDraw] : dessiner un créneau sur une zone vide. */
internal class LaneActions(val onOpen: (eventId: String) -> Unit, val onDraw: (Slot) -> Unit)

/**
 * Les frises du jour (planche H3.1). Décoratives pour le lecteur d'écran : la liste, dessous, dit la même chose, et
 * « Ajouter après coup » fait de même que dessiner.
 *
 * [only] : la frise d'un seul type, au-dessus du détail d'une saisie (H3.5). [drawable] : les types qu'on peut dessiner.
 */
@Composable
internal fun LaneCard(
    day: JournalDay,
    now: Instant,
    selected: String? = null,
    only: JournalGroup? = null,
    drawable: List<EventKind> = emptyList(),
    actions: LaneActions? = null,
) = Card(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
    // Les noms grandissent avec le texte du téléphone, et les frises leur laissent la place.
    val labels = with(LocalDensity.current) { 64.sp.toDp() }.coerceAtLeast(64.dp)
    val span = DaySpan(day.from, day.to)
    @Composable
    fun row(group: JournalGroup, marks: List<Mark>, height: Dp) = LaneRow(group, labels) {
        LaneStrip(marks, span, now, selected, height, HalfGap, drawable.find { it in group.kinds }, actions)
    }
    Column(Modifier.padding(vertical = if (only == null) 0.dp else HalfGap)) {
        if (day.outings != null && only.let { it == null || it == JournalGroup.Outings }) row(JournalGroup.Outings, day.outings, OutingHeight)
        val lanes = when (only) {
            null -> day.lanes
            JournalGroup.Outings -> emptyList()
            else -> listOf(Lane(only, day.marks(only.kinds)))
        }
        val nowColor = Serelina.colors.text
        val showNow = only == null && now in day.from..day.to
        Column(
            Modifier.drawWithContent {
                drawContent()
                if (showNow) inset(left = (labels + Space.s).toPx(), top = 0f, right = 0f, bottom = 0f) { drawNow(span.at(now) * size.width, nowColor) }
            },
        ) {
            lanes.forEach { row(it.group, it.marks, LaneHeight) }
        }
        HourAxis(dayHours(day), Modifier.padding(start = labels + Space.s, top = HalfGap))
    }
}

@Composable
private fun LaneRow(group: JournalGroup, labels: Dp, strip: @Composable () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalAlignment = Alignment.CenterVertically) {
    Text(stringResource(group.label), Modifier.width(labels), color = Serelina.colors.text2, style = Serelina.type.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    strip()
}

/** « 0 h », 6, 12, 18, 24. */
@Composable
private fun dayHours(day: JournalDay): List<AxisHour> {
    val clock = LocalHouseholdClock.current
    val span = DaySpan(day.from, day.to)
    // Un jour de changement d'heure, 6 h ne tombe pas 6 h après minuit.
    fun at(hour: Int) = (day.from + hour.hours).let { it + (hour - clock.local(it).hour).hours }
    return listOf(AxisHour(stringResource(Res.string.axis_midnight), 0f)) +
        listOf(6, 12, 18).map { AxisHour("$it", span.at(at(it))) } +
        AxisHour("24", 1f)
}
