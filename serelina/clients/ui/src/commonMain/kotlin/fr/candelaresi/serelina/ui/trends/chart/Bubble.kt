package fr.candelaresi.serelina.ui.trends.chart

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space
import kotlin.math.roundToInt

/** La date et les valeurs d'un jour touché. */
@Immutable
internal class BubbleText(val title: String, val text: String) {
    /** Pour le lecteur d'écran. */
    val spoken get() = "$title, $text"
}

/** Un point n'a pas de largeur : la place qu'on laisse autour de lui, de 0 à 1. */
internal fun columnAround(place: Float): ClosedFloatingPointRange<Float> = (place - POINT_REACH).coerceAtLeast(0f)..(place + POINT_REACH).coerceAtMost(1f)

private const val POINT_REACH = 0.03f

/**
 * Pose la bulle de [text] à côté de la colonne touchée, sans la cacher : à droite, ou à gauche quand elle n'y tient pas.
 * [column] : les bords de la colonne, de 0 à 1. [above] : dans une carte basse, au-dessus du dessin, sur le chiffre : aucune barre n'est cachée.
 */
@Composable
internal fun WithBubble(text: BubbleText?, column: ClosedFloatingPointRange<Float>?, above: Boolean = false, chart: @Composable () -> Unit) {
    val lift = Space.xl
    Layout({
        chart()
        if (text != null && column != null) Bubble(text)
    }) { elements, constraints ->
        val drawn = elements.first().measure(constraints)
        // Du côté le plus large, et jamais plus large que lui : la colonne touchée reste visible.
        val side = if (column == null || above) 1f else maxOf(column.start, 1 - column.endInclusive)
        val bubble = elements.getOrNull(1)?.measure(Constraints(maxWidth = (side * drawn.width).toInt()))
        layout(drawn.width, drawn.height) {
            drawn.place(0, 0)
            if (bubble == null || column == null) return@layout
            if (above) {
                val middle = ((column.start + column.endInclusive) / 2 * drawn.width).roundToInt()
                return@layout bubble.place((middle - bubble.width / 2).coerceIn(0, drawn.width - bubble.width), -bubble.height)
            }
            val right = (column.endInclusive * drawn.width).roundToInt()
            val left = (column.start * drawn.width).roundToInt() - bubble.width
            val x = if (right + bubble.width <= drawn.width) right else left.coerceAtLeast(0)
            bubble.place(x, minOf(lift.roundToPx(), (drawn.height - bubble.height).coerceAtLeast(0)))
        }
    }
}

@Composable
private fun Bubble(text: BubbleText) = Column(
    // L'anneau de la couleur du fond la détache des barres, qui ont parfois la même couleur qu'elle.
    Modifier.clip(BubbleRing).background(Serelina.surface.background).padding(2.dp)
        .background(Serelina.colors.primary, Shapes.field).padding(horizontal = 10.dp, vertical = Space.s),
) {
    val color = Serelina.colors.onPrimary
    Text(text.title, color = color, style = Serelina.type.labelStrong)
    Text(text.text, color = color, style = Serelina.type.label)
}

private val BubbleRing = RoundedCornerShape(14.dp)
