package fr.candelaresi.serelina.ui.journal.period

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.insetSurface
import fr.candelaresi.serelina.ui.event.SEPARATOR
import fr.candelaresi.serelina.ui.journal.JournalGroup
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.days_letter
import fr.candelaresi.serelina.ui.resources.days_short
import fr.candelaresi.serelina.ui.resources.month_bar_diapers
import fr.candelaresi.serelina.ui.resources.month_bar_feeds
import fr.candelaresi.serelina.ui.resources.month_bar_sleep
import fr.candelaresi.serelina.ui.theme.DataColors
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.dayAndLongMonth
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** Une case, et la plus haute de ses barres. */
private enum class CellSize(val cell: Dp, val bar: Dp, val barWidth: Dp) {
    Compact(46.dp, 20.dp, 18.dp),
    Medium(60.dp, 30.dp, 24.dp),
    Large(84.dp, 48.dp, 32.dp),
    ;

    companion object {
        fun of(window: WindowClass) = entries[window.ordinal]
    }
}

/**
 * Le mois en cases, une barre par jour (planche H3.4). La hauteur part de zéro : deux fois plus haut, c'est deux fois
 * plus. Aucune nuance de couleur, aucun jugement.
 */
@Composable
internal fun MonthCard(month: JournalPeriod, measure: JournalGroup, today: LocalDate, selected: LocalDate?, onDay: (LocalDate) -> Unit) = Card(Modifier.fillMaxWidth()) {
    val size = CellSize.of(LocalScreenContext.current.window)
    val series = month.of(measure)
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(Modifier.fillMaxWidth().padding(bottom = Space.xs).clearAndSetSemantics {}, Arrangement.spacedBy(Space.xs)) {
            stringArrayResource(if (size == CellSize.Compact) Res.array.days_letter else Res.array.days_short).forEach {
                Text(it, Modifier.weight(1f).wrapContentWidth(unbounded = true), color = Serelina.colors.text2, style = Serelina.type.caption, maxLines = 1, softWrap = false)
            }
        }
        weeksOf(month.dates).forEach { week ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.xs)) {
                week.forEach { date ->
                    if (date == null) Spacer(Modifier.weight(1f))
                    else DayCell(date, series?.get(date), series?.highest ?: 0, measure, size, date <= today, date == today, date == selected, Modifier.weight(1f)) { onDay(date) }
                }
            }
        }
    }
    Text(stringResource(legendOf(measure)), color = Serelina.colors.text2, style = Serelina.type.caption)
}

/** Les jours rangés du lundi au dimanche. `null` : une case d'un autre mois. */
internal fun weeksOf(dates: List<LocalDate>): List<List<LocalDate?>> {
    val before = dates.firstOrNull()?.let { it.dayOfWeek.isoDayNumber - 1 } ?: return emptyList()
    val cells = List<LocalDate?>(before) { null } + dates
    return cells.chunked(7).map { week -> week + List(7 - week.size) { null } }
}

@Composable
private fun DayCell(
    date: LocalDate,
    value: Long?,
    highest: Long,
    measure: JournalGroup,
    size: CellSize,
    past: Boolean,
    today: Boolean,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = Serelina.colors
    val spoken = dayAndLongMonth(date) + SEPARATOR + stringResource(measure.label) + " " + measureText(measure, value)
    Column(
        modifier.heightIn(min = size.cell).clip(Shapes.small)
            .then(if (past) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .insetSurface(Shapes.small)
            .then(if (selected) Modifier.background(colors.selected).border(Sizes.buttonLine, colors.text, Shapes.small) else Modifier)
            .semantics(mergeDescendants = true) { this.selected = selected }
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(top = Space.xs, bottom = 3.dp),
        Arrangement.SpaceBetween,
        Alignment.CenterHorizontally,
    ) {
        Text(
            "${date.day}",
            color = if (!past) colors.text3 else if (today) colors.text else colors.text2,
            style = if (today) Serelina.type.caption.copy(fontWeight = FontWeight.Bold) else Serelina.type.caption,
        )
        if (value != null && value > 0) {
            val height = (size.bar * (value.toFloat() / highest)).coerceAtLeast(2.dp)
            Box(Modifier.padding(horizontal = Space.xs).width(size.barWidth).height(height).background(colorOf(measure, colors.data), BarShape))
        }
    }
}

private val BarShape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 1.dp, bottomEnd = 1.dp)

private fun colorOf(measure: JournalGroup, data: DataColors) = when (measure) {
    JournalGroup.Sleep -> data.sleep
    JournalGroup.Feeds -> data.feeding
    else -> data.diaper
}

private fun legendOf(measure: JournalGroup) = when (measure) {
    JournalGroup.Sleep -> Res.string.month_bar_sleep
    JournalGroup.Feeds -> Res.string.month_bar_feeds
    else -> Res.string.month_bar_diapers
}
