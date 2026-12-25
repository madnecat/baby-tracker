package fr.candelaresi.serelina.ui.today.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.TimelineSegmentResponse
import fr.candelaresi.serelina.ui.components.ListDivider
import fr.candelaresi.serelina.ui.components.hatch
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.axis_now
import fr.candelaresi.serelina.ui.resources.axis_yesterday
import fr.candelaresi.serelina.ui.resources.legend_bottle
import fr.candelaresi.serelina.ui.resources.legend_breastfeeding
import fr.candelaresi.serelina.ui.resources.legend_diaper
import fr.candelaresi.serelina.ui.resources.legend_medication
import fr.candelaresi.serelina.ui.resources.legend_outing
import fr.candelaresi.serelina.ui.resources.legend_sleep
import fr.candelaresi.serelina.ui.theme.DataColors
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.spokenTime
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// La frise des dernières 24 h (Ref-Frise 24 h). Décorative pour le lecteur d'écran : les compteurs et les dernières
// saisies disent la même chose en mots.

/** La hauteur de la frise, et ce dont le trait de « maintenant » la dépasse. */
private val StripHeight = 30.dp
private val NowOverflow = 3.dp

/** Une barre plus courte que ça ne se verrait pas. */
private val MinSleepWidth = 2.dp

private val AXIS_STEP = 6.hours

/** [now] : le bord droit. La frise avance donc toute seule, même sans nouvelle réponse. */
@Composable
internal fun Timeline(segments: List<TimelineSegmentResponse>, now: Instant) =
    Column(Modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.spacedBy(6.dp)) {
        Strip(segments, now)
        Axis(now)
        Legend()
    }

@Composable
private fun Strip(segments: List<TimelineSegmentResponse>, now: Instant) {
    val data = Serelina.colors.data
    val nowColor = Serelina.colors.text
    val from = now - 1.days
    val pieces = remember(segments, now) {
        segments.mapNotNull { segment ->
            val kind = EventKind.of(segment.type) ?: return@mapNotNull null
            StripPiece(kind, share(Instant.parse(segment.from), from), share(if (segment.running) now else Instant.parse(segment.to), from))
        }
    }
    Canvas(Modifier.fillMaxWidth().padding(top = Space.xs).height(StripHeight + NowOverflow * 2)) {
        inset(horizontal = 0f, vertical = NowOverflow.toPx()) {
            clipRect(top = 0f, bottom = size.height) {
                // Le sommeil d'abord, puis les tétées : le reste se pose dessus.
                pieces.sortedWith(compareByDescending<StripPiece> { it.kind == EventKind.Sleep }.thenByDescending { it.kind == EventKind.Breastfeeding }).forEach { draw(it, data) }
            }
        }
        val line = 2.dp.toPx()
        drawRoundRect(nowColor, Offset(size.width - line, 0f), Size(line, size.height), CornerRadius(line / 2))
    }
}

/** Un morceau, en parts de la largeur : 0 à gauche, 1 maintenant. */
private class StripPiece(val kind: EventKind, val from: Float, val to: Float)

private fun share(time: Instant, from: Instant): Float = ((time - from) / 1.days).toFloat().coerceIn(0f, 1f)

private fun DrawScope.draw(piece: StripPiece, data: DataColors) {
    val left = piece.from * size.width
    val right = piece.to * size.width
    when (piece.kind) {
        EventKind.Sleep -> {
            val height = 8.dp.toPx()
            val width = (right - left).coerceAtLeast(MinSleepWidth.toPx())
            drawRoundRect(data.sleep, Offset(left, size.height - 2.dp.toPx() - height), Size(width, height), CornerRadius(height / 2))
        }
        // Sa vraie durée, comme dans le Journal ; un biberon, instantané, reste un trait.
        EventKind.Breastfeeding -> feedLine(data.feeding, left, maxOf(right - left, FeedWidth.toPx()))
        EventKind.Bottle -> feedLine(data.bottle, left - FeedWidth.toPx() / 2, FeedWidth.toPx())
        EventKind.Diaper -> drawCircle(data.diaper, 4.dp.toPx(), Offset(left, 16.dp.toPx()))
        EventKind.Medication -> diamond(data.other, Offset(left, 16.dp.toPx()))
        EventKind.Outing -> hatch(data.outing, Offset(left, 0f), Size((right - left).coerceAtLeast(6.dp.toPx()), 6.dp.toPx()))
        // La température et le temps sur le ventre ne sont pas dans la légende : ils ne se dessinent pas.
        else -> Unit
    }
}

/** Le trait d'un biberon, et la plus petite barre d'une tétée. */
private val FeedWidth = 3.dp

private fun DrawScope.feedLine(color: Color, x: Float, width: Float) {
    val top = 9.dp.toPx()
    drawRoundRect(color, Offset(x, top), Size(width, size.height - top), CornerRadius(minOf(width / 2, 3.dp.toPx())))
}

private fun DrawScope.diamond(color: Color, center: Offset) =
    rotate(45f, center) { (3.5).dp.toPx().let { drawRect(color, center - Offset(it, it), Size(it * 2, it * 2)) } }

/** « hier 14 h », « 20 h », « 2 h », « 8 h », « maintenant », chaque heure à sa vraie place. */
@Composable
private fun Axis(now: Instant) {
    val clock = LocalHouseholdClock.current
    val from = now - 1.days
    val hour = from - clock.local(from).time.let { it.minute.minutes + it.second.seconds }
    // La dernière laisse la place à « maintenant ».
    val hours = List(4) { hour + AXIS_STEP * it }
    val color = Serelina.colors.text2
    Layout(content = {
        hours.forEachIndexed { index, time ->
            val text = spokenTime(LocalTime(clock.local(time).hour, 0))
            Text(if (index == 0) stringResource(Res.string.axis_yesterday, text) else text, color = color, softWrap = false, style = Serelina.type.caption)
        }
        Text(stringResource(Res.string.axis_now), softWrap = false, style = Serelina.type.caption.copy(fontWeight = FontWeight.SemiBold))
    }) { labels, constraints ->
        val placed = labels.map { it.measure(Constraints()) }
        val width = constraints.maxWidth
        val nowLabel = placed.last()
        layout(width, placed.maxOf { it.height }) {
            nowLabel.place(width - nowLabel.width, 0)
            val gap = 6.dp.roundToPx()
            var free = 0
            hours.forEachIndexed { index, time ->
                val label = placed[index]
                val x = (share(time, from) * width).roundToInt() - if (index == 0) 0 else label.width / 2
                // Une grande taille de texte : mieux vaut une heure de moins que deux heures l'une sur l'autre.
                if (x < free || x + label.width + gap > width - nowLabel.width) return@forEachIndexed
                label.place(x, 0)
                free = x + label.width + gap
            }
        }
    }
}

/** Six signes, trois par ligne, toujours les mêmes : on apprend la frise une fois. */
@Composable
private fun Legend() {
    val data = Serelina.colors.data
    Column(Modifier.fillMaxWidth()) {
        ListDivider()
        Row(Modifier.padding(top = Space.s)) {
            LegendItem(Res.string.legend_sleep) { drawRoundRect(data.sleep, Offset(0f, size.height / 2 - 2.dp.toPx()), Size(size.width, 4.dp.toPx()), CornerRadius(2.dp.toPx())) }
            LegendItem(Res.string.legend_breastfeeding) { legendLine(data.feeding) }
            LegendItem(Res.string.legend_bottle) { legendLine(data.bottle) }
        }
        Row(Modifier.padding(top = Space.xs)) {
            LegendItem(Res.string.legend_diaper) { drawCircle(data.diaper, 3.dp.toPx()) }
            LegendItem(Res.string.legend_medication) { diamond(data.other, center) }
            LegendItem(Res.string.legend_outing) { hatch(data.outing, Offset(0f, size.height / 2 - 3.dp.toPx()), Size(size.width, 6.dp.toPx())) }
        }
    }
}

private fun DrawScope.legendLine(color: Color) =
    drawRoundRect(color, Offset(center.x - 1.dp.toPx(), 0f), Size(2.dp.toPx(), size.height), CornerRadius(1.dp.toPx()))

@Composable
private fun RowScope.LegendItem(label: StringResource, draw: DrawScope.() -> Unit) =
    Row(Modifier.weight(1f), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
        Canvas(Modifier.size(width = 14.dp, height = 11.dp), draw)
        Text(stringResource(label), color = Serelina.colors.text2, style = Serelina.type.caption)
    }
