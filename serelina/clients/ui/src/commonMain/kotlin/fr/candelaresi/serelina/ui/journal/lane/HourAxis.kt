package fr.candelaresi.serelina.ui.journal.lane

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import kotlin.math.roundToInt

/** Une heure sous une frise. [at] : sa place, de 0 (à gauche) à 1. */
@Immutable
internal class AxisHour(val text: String, val at: Float)

/** Les heures sous une frise, chacune à sa vraie place. La première et la dernière ne dépassent pas. */
@Composable
internal fun HourAxis(hours: List<AxisHour>, modifier: Modifier = Modifier) {
    val color = Serelina.colors.text2
    Layout({ hours.forEach { Text(it.text, color = color, softWrap = false, style = Serelina.type.caption) } }, modifier) { labels, constraints ->
        val placed = labels.map { it.measure(Constraints()) }
        val width = constraints.maxWidth
        val gap = 4.dp.roundToPx()
        layout(width, placed.maxOfOrNull { it.height } ?: 0) {
            var free = 0
            placed.forEachIndexed { index, label ->
                val x = ((hours[index].at * width).roundToInt() - label.width / 2).coerceIn(0, (width - label.width).coerceAtLeast(0))
                // Une grande taille de texte : mieux vaut une heure de moins que deux l'une sur l'autre.
                if (x < free) return@forEachIndexed
                label.place(x, 0)
                free = x + label.width + gap
            }
        }
    }
}
