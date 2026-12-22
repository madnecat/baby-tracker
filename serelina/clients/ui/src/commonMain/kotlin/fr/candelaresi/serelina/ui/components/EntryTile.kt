package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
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

/** Un des grands boutons d'un choix en un appui (la couche). Mêmes couleurs que [SecondaryButton]. */
@Composable
internal fun ChoiceTile(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = Serelina.colors
    val fill = Serelina.surface.secondaryFill.takeIf { enabled }
    val line = when {
        !enabled -> colors.line
        fill == null -> colors.text
        else -> null
    }
    Box(
        modifier
            .heightIn(min = 72.dp)
            .clip(Shapes.card)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .then(if (fill == null) Modifier else Modifier.background(fill))
            .then(if (line == null) Modifier else Modifier.border(Sizes.buttonLine, line, Shapes.card))
            .padding(Space.s),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (enabled) colors.text else colors.text3,
            style = Serelina.type.title,
            textAlign = TextAlign.Center,
        )
    }
}
