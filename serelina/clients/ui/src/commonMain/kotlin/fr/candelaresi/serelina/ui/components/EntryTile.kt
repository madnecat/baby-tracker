package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource

/** Une tuile de la feuille du + : ce qu'on note, et la valeur probable en dessous. */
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
            Text(
                title,
                style = Serelina.type.button.copy(hyphens = Hyphens.Auto),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) {
                Text(
                    detail,
                    color = Serelina.colors.text2,
                    style = Serelina.type.caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Sous cette largeur (à la taille de texte normale), « Température » ne tient plus dans une demi-ligne. */
private val TwoColumnsMinWidth = 300.dp

/**
 * Les tuiles de la feuille du +, deux par ligne, ou une seule quand la place manque : aucun mot n'est coupé.
 *
 * [tile] dessine la tuile d'un index, en posant le `Modifier` reçu.
 */
@Composable
internal fun EntryTileGrid(count: Int, modifier: Modifier = Modifier, tile: @Composable (Int, Modifier) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val columns = if (maxWidth < TwoColumnsMinWidth * LocalDensity.current.fontScale) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            (0 until count).chunked(columns).forEach { line ->
                // Les tuiles d'une ligne prennent la hauteur de la plus grande.
                Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                    line.forEach { tile(it, Modifier.weight(1f).fillMaxHeight()) }
                    // Une dernière tuile seule garde sa demi-largeur.
                    repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
