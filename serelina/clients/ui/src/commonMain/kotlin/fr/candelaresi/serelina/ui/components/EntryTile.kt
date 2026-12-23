package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource

/** Une tuile de la feuille du + : ce qu'on note, et la valeur probable en dessous. Un texte long agrandit la tuile. */
@Composable
internal fun EntryTile(
    icon: DrawableResource,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
) {
    Row(
        modifier
            .heightIn(min = 64.dp)
            .clip(Shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .insetSurface(Shapes.card)
            .padding(horizontal = Space.m, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label = null, size = Sizes.tileIcon)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = Serelina.type.button)
            if (detail != null) Text(detail, color = Serelina.colors.text2, style = Serelina.type.caption)
        }
    }
}

/**
 * Les tuiles de la feuille du +, deux par ligne. Si un mot ne tient pas dans une demi-ligne, une seule par ligne :
 * aucun mot n'est coupé, quelle que soit la langue ou la taille de texte.
 */
@Composable
internal fun EntryTileGrid(modifier: Modifier = Modifier, tiles: @Composable () -> Unit) {
    Layout(tiles, modifier.fillMaxWidth()) { measurables, constraints ->
        val gap = 10.dp.roundToPx()
        val half = (constraints.maxWidth - gap) / 2
        // La largeur minimale d'une tuile est celle de son mot le plus long.
        val columns = if (measurables.all { it.minIntrinsicWidth(Constraints.Infinity) <= half }) 2 else 1
        val width = if (columns == 2) half else constraints.maxWidth
        val lines = measurables.chunked(columns).map { line ->
            // Les tuiles d'une ligne prennent la hauteur de la plus grande.
            val height = line.maxOf { it.minIntrinsicHeight(width) }
            line.map { it.measure(Constraints.fixed(width, height)) }
        }
        val height = lines.sumOf { it.first().height + gap } - gap
        layout(constraints.maxWidth, height.coerceAtLeast(0)) {
            var y = 0
            lines.forEach { line ->
                line.forEachIndexed { column, tile -> tile.placeRelative(column * (width + gap), y) }
                y += line.first().height + gap
            }
        }
    }
}
