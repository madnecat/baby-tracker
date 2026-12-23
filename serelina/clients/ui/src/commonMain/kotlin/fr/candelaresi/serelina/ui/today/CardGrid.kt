package fr.candelaresi.serelina.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.theme.Space

/** Le nombre de colonnes, d'après la place qu'il reste à l'écran : le panneau de droite en prend (planches H9.2 à H9.5). */
internal fun columnsFor(width: Dp) = when {
    width < 520.dp -> 1
    width < 820.dp -> 2
    else -> 3
}

/** Ce que la planche H9.4 donne au minuteur quand une température est à côté. */
private const val TIMERS_SHARE = 0.62f

/** Le temps qu'une carte met à s'ouvrir ou à se refermer. */
private const val CARD_MILLIS = 250

/**
 * Les cartes en une à trois colonnes. Au téléphone, une colonne dans l'ordre du serveur. Plus large :
 *
 * - le minuteur prend toute la largeur, avec la température à côté s'il y a trois colonnes ;
 * - les petites cartes remplissent chacune la colonne la plus courte ;
 * - la frise des 24 h prend toute la largeur en dessous, ou au-dessus quand on l'a mise en premier. [stripInColumn] :
 *   dans une colonne, comme une autre carte (un aidant, planche H10.10).
 */
@Composable
internal fun CardGrid(cards: List<ShownCard>, columns: Int, stripInColumn: Boolean, card: @Composable (ShownCard) -> Unit) {
    val gap = if (columns == 1) Space.m else Space.l
    val item: @Composable (ShownCard) -> Unit = { shown -> key(shown.card) { Appearing(shown, gap) { card(shown) } } }
    // Chaque carte porte l'écart sous elle, et le referme avec elle.
    Column(Modifier.fillMaxWidth()) {
        if (columns == 1) return@Column cards.forEach { item(it) }
        val head = cards.filter { it.card == TodayCard.Timers || columns > 2 && it.card == TodayCard.Temperature && cards.first().card == TodayCard.Timers }
        val strip = cards.find { it.card == TodayCard.Last24h && !stripInColumn }
        val rest = cards - head.toSet()
        if (head.size == 2) HeadRow({ item(head[0]) }, { item(head[1]) }, gap) else head.forEach { item(it) }
        val stripFirst = strip != null && rest.firstOrNull() == strip
        if (stripFirst) item(strip)
        ShortestColumns(columns, gap) { rest.filter { it != strip }.forEach { item(it) } }
        if (strip != null && !stripFirst) item(strip)
    }
}

@Composable
private fun HeadRow(timers: @Composable () -> Unit, temperature: @Composable () -> Unit, gap: Dp) =
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        Box(Modifier.weight(TIMERS_SHARE)) { timers() }
        Box(Modifier.weight(1 - TIMERS_SHARE)) { temperature() }
    }

/** Déjà là à l'ouverture de l'écran, une carte ne s'anime pas ; ensuite, elle s'ouvre et se referme. */
@Composable
private fun Appearing(shown: ShownCard, gap: Dp, content: @Composable () -> Unit) {
    val opened = remember { MutableTransitionState(!shown.entering) }
    opened.targetState = shown.visible
    AnimatedVisibility(
        opened,
        enter = fadeIn(tween(CARD_MILLIS)) + expandVertically(tween(CARD_MILLIS)),
        exit = fadeOut(tween(CARD_MILLIS)) + shrinkVertically(tween(CARD_MILLIS)),
    ) { Box(Modifier.fillMaxWidth().padding(bottom = gap), propagateMinConstraints = true) { content() } }
}

/** Chaque élément va dans la colonne la plus courte, la première en cas d'égalité. */
@Composable
private fun ShortestColumns(columns: Int, gap: Dp, content: @Composable () -> Unit) = Layout(content) { elements, constraints ->
    val space = gap.roundToPx()
    val width = (constraints.maxWidth - space * (columns - 1)) / columns
    val placed = elements.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
    val places = placeInColumns(placed.map { it.height }, columns)
    layout(constraints.maxWidth, places.heights.max()) {
        placed.forEachIndexed { index, element ->
            val (column, y) = places.places[index]
            element.placeRelative(column * (width + space), y)
        }
    }
}

/** Pour chaque élément, sa colonne et sa hauteur de départ ; et la hauteur finale de chaque colonne. */
internal class ColumnPlaces(val places: List<Pair<Int, Int>>, val heights: List<Int>)

internal fun placeInColumns(elementHeights: List<Int>, columns: Int): ColumnPlaces {
    val heights = MutableList(columns) { 0 }
    val places = elementHeights.map { height ->
        val column = heights.indices.minBy { heights[it] }
        (column to heights[column]).also { heights[column] += height }
    }
    return ColumnPlaces(places, heights)
}
