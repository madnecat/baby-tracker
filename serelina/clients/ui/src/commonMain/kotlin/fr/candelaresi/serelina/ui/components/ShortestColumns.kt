package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

/** Chaque élément va dans la colonne la plus courte, la première en cas d'égalité. */
@Composable
internal fun ShortestColumns(columns: Int, gap: Dp, content: @Composable () -> Unit) = Layout(content) { elements, constraints ->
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
