package fr.candelaresi.serelina.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import fr.candelaresi.serelina.ui.theme.Space

/**
 * Des éléments côte à côte, à parts égales sur toute la largeur : les boutons d'une carte ou d'une feuille.
 *
 * Quand un libellé ne tient plus dans sa part (grande taille de texte, langue plus longue), ils passent l'un sous
 * l'autre : la mise en page change, jamais la taille du texte, et aucun mot n'est coupé (design-system.md, § 2).
 */
@Composable
internal fun EqualRow(modifier: Modifier = Modifier, gap: Dp = Space.s, content: @Composable () -> Unit) {
    Layout(content, modifier) { elements, constraints ->
        val space = gap.roundToPx()
        // Sans largeur imposée (dans un défilement horizontal), chacun prend celle du plus large.
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else {
            val widest = elements.maxOfOrNull { it.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
            widest * elements.size + space * (elements.size - 1).coerceAtLeast(0)
        }
        val share = (width - space * (elements.size - 1)) / elements.size.coerceAtLeast(1)
        // La largeur qu'il faudrait à chacun pour tenir sur une ligne.
        val sideBySide = elements.all { it.maxIntrinsicWidth(Constraints.Infinity) <= share }

        if (sideBySide) {
            // Tous à la hauteur du plus haut.
            val height = elements.maxOfOrNull { it.minIntrinsicHeight(share) } ?: 0
            val placed = elements.map { it.measure(Constraints(share, share, height, Constraints.Infinity)) }
            layout(width, placed.maxOfOrNull { it.height } ?: 0) {
                placed.forEachIndexed { index, element -> element.placeRelative(index * (share + space), 0) }
            }
        } else {
            val placed = elements.map { it.measure(Constraints(minWidth = width, maxWidth = width)) }
            layout(width, placed.sumOf { it.height } + space * (placed.size - 1)) {
                var y = 0
                placed.forEach { element ->
                    element.placeRelative(0, y)
                    y += element.height + space
                }
            }
        }
    }
}
