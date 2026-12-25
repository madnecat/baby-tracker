package fr.candelaresi.serelina.ui.journal.lane

import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import kotlin.math.roundToInt

/** Une heure sous une frise, ou un jour sous un graphique. [at] : sa place, de 0 (à gauche) à 1. [strong] : « auj. », jamais omis. */
@Immutable
internal class AxisHour(val text: String, val at: Float, val strong: Boolean = false)

/** Les heures sous une frise, chacune à sa vraie place. La première et la dernière ne dépassent pas de plus de [overhang]. */
@Composable
internal fun HourAxis(hours: List<AxisHour>, modifier: Modifier = Modifier, overhang: Dp = 0.dp) {
    val colors = Serelina.colors
    val caption = Serelina.type.caption
    Layout({
        hours.forEach {
            Text(it.text, color = if (it.strong) colors.text else colors.text2, softWrap = false, style = if (it.strong) caption.copy(fontWeight = FontWeight.Bold) else caption)
        }
    }, modifier) { labels, constraints ->
        val placed = labels.map { it.measure(Constraints()) }
        val width = constraints.maxWidth
        val gap = 4.dp.roundToPx()
        val over = overhang.roundToPx()
        layout(width, placed.maxOfOrNull { it.height } ?: 0) {
            val places = placed.mapIndexed { index, label -> ((hours[index].at * width).roundToInt() - label.width / 2).coerceIn(-over, (width + over - label.width).coerceAtLeast(-over)) }
            val reserved = places.zip(hours).filter { it.second.strong }.minOfOrNull { it.first } ?: Int.MAX_VALUE
            var free = -over
            placed.forEachIndexed { index, label ->
                val x = places[index]
                if (!hours[index].strong && x + label.width + gap > reserved) return@forEachIndexed
                // Une grande taille de texte : mieux vaut une heure de moins que deux l'une sur l'autre.
                if (x < free) return@forEachIndexed
                label.place(x, 0)
                free = x + label.width + gap
            }
        }
    }
}
