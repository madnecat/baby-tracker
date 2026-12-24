package fr.candelaresi.serelina.ui.journal.period

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.journal.lane.DaySpan
import fr.candelaresi.serelina.ui.navigation.LocalScreenContext
import fr.candelaresi.serelina.ui.navigation.WindowClass
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.axis_midnight
import fr.candelaresi.serelina.ui.resources.days_letter
import fr.candelaresi.serelina.ui.resources.days_short
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.longDate
import kotlin.time.Instant
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/** La hauteur des colonnes : 24 h. */
private fun columnHeight(window: WindowClass): Dp = when (window) {
    WindowClass.Compact -> 260.dp
    WindowClass.Medium -> 380.dp
    WindowClass.Large -> 470.dp
}

private val HoursWidth = 24.dp

/** Les sept jours en colonnes. [selected] : celui de la carte à côté ; `null` sur téléphone. Un jour à venir ne se touche pas. */
@Composable
internal fun WeekCard(week: JournalPeriod, now: Instant, today: LocalDate, selected: LocalDate?, onDay: (LocalDate) -> Unit) = Card(Modifier.fillMaxWidth()) {
    val height = columnHeight(LocalScreenContext.current.window)
    val names = stringArrayResource(if (selected == null) Res.array.days_letter else Res.array.days_short)
    val zone = LocalHouseholdClock.current.timeZone
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
        Hours(height)
        week.columns.forEachIndexed { index, column ->
            val open = column.date <= today
            val spoken = longDate(column.date)
            Column(
                Modifier.weight(1f).clip(Shapes.small)
                    .then(if (open) Modifier.clickable(role = Role.Button) { onDay(column.date) } else Modifier)
                    .then(if (column.date == selected) Modifier.background(Serelina.colors.selected).semantics { this.selected = true } else Modifier)
                    .padding(vertical = Space.xs),
                Arrangement.spacedBy(6.dp),
                Alignment.CenterHorizontally,
            ) {
                Text(
                    names.getOrElse(index) { "" },
                    Modifier.wrapContentWidth(unbounded = true).clearAndSetSemantics { contentDescription = spoken },
                    color = if (column.date == today) Serelina.colors.text else Serelina.colors.text2,
                    style = if (column.date == today) Serelina.type.caption.copy(fontWeight = FontWeight.Bold) else Serelina.type.caption,
                    maxLines = 1,
                    softWrap = false,
                )
                DayColumn(column, spanOf(column.date, zone), now, Modifier.fillMaxWidth().height(height))
            }
        }
    }
}

private fun spanOf(date: LocalDate, zone: TimeZone) = DaySpan(date.atStartOfDayIn(zone), date.plus(1, DateTimeUnit.DAY).atStartOfDayIn(zone))

/** « 0 h », 6, 12, 18, 24, de haut en bas. */
@Composable
private fun Hours(height: Dp) = Box(Modifier.width(HoursWidth * LocalDensity.current.fontScale.coerceAtLeast(1f)).padding(vertical = Space.xs).height(height).clearAndSetSemantics {}) {
    listOf(stringResource(Res.string.axis_midnight), "6", "12", "18", "24").forEachIndexed { index, text ->
        // La première commence en haut, la dernière finit en bas, les autres sont en face de leur heure.
        val align = when (index) {
            0 -> Alignment.Top
            4 -> Alignment.Bottom
            else -> Alignment.CenterVertically
        }
        Text(
            text,
            Modifier.align(Alignment.TopStart).offset(y = height * index / 4 - if (index == 0) 0.dp else if (index == 4) 14.dp else 7.dp).height(14.dp).wrapContentHeight(align, unbounded = true),
            color = Serelina.colors.text2,
            style = Serelina.type.caption,
            textAlign = TextAlign.Start,
            softWrap = false,
        )
    }
}

@Composable
private fun DayColumn(column: WeekColumn, span: DaySpan, now: Instant, modifier: Modifier) {
    val colors = Serelina.colors
    val fill = Serelina.surface.background
    Canvas(modifier) {
        drawColumnMarks(column, span, now, colors.data)
        drawColumnFrame(colors.line)
        column.dots.forEach { drawDot(it, span, colors.data, fill, colors.text2) }
        if (now in span.from..span.to) drawColumnNow(span.at(now) * size.height, colors.text)
    }
}
