package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.semantics.Role
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes

/** Le fond d'une carte, avec son filet quand le thème en a un. Avec [onClick], toute la surface se touche. */
@Composable
internal fun Modifier.cardSurface(shape: Shape, onClick: (() -> Unit)? = null): Modifier {
    val card = Serelina.colors.card
    return clip(shape)
        .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
        .background(card.background)
        .hairline(card.outline, shape)
}

/** Le fond d'une tuile ou d'un encart, avec son filet quand le thème en a un. À poser après `clickable`. */
@Composable
internal fun Modifier.insetSurface(shape: Shape): Modifier {
    val surface = Serelina.surface
    return background(surface.inset, shape).hairline(surface.insetOutline, shape)
}

private fun Modifier.hairline(color: Color?, shape: Shape) =
    if (color == null) this else border(Sizes.hairline, color, shape)
