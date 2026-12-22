package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

/** La carte de la charte. Avec [onClick], toute la carte se touche. */
@Composable
internal fun Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val look = Serelina.colors.card
    val outline = look.outline
    OnCard {
        Column(
            modifier
                .clip(Shapes.card)
                .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
                .background(look.background)
                .then(if (outline == null) Modifier else Modifier.border(Sizes.hairline, outline, Shapes.card))
                .padding(Space.l),
            verticalArrangement = Arrangement.spacedBy(Space.s),
            content = content,
        )
    }
}

/** La carte type : un libellé, une valeur en grand, une précision. Le lecteur d'écran la lit d'un bloc. */
@Composable
internal fun SummaryCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    detail: String? = null,
    onClick: (() -> Unit)? = null,
) = Card(modifier.semantics(mergeDescendants = true) {}, onClick) {
    SplitRow(
        start = { Text(label, it, color = Serelina.colors.text2, style = Serelina.type.label) },
        end = note?.let { { Text(note, color = Serelina.colors.text3, style = Serelina.type.label) } },
    )
    Text(value, style = Serelina.type.figure)
    if (detail != null) Text(detail, color = Serelina.colors.text2, style = Serelina.type.label)
}

/**
 * [start] à gauche, [end] à droite ; [end] passe à la ligne quand les deux ne tiennent pas côte à côte.
 * [start] doit poser le `Modifier` reçu, qui garde l'écart entre les deux.
 */
@Composable
internal fun SplitRow(start: @Composable (Modifier) -> Unit, end: (@Composable () -> Unit)?) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        start(if (end == null) Modifier else Modifier.padding(end = Space.s))
        end?.invoke()
    }
}

/** Le fond d'une tuile ou d'un encart, avec son filet quand le thème en a un. À poser après `clickable`. */
@Composable
internal fun Modifier.insetSurface(shape: Shape): Modifier {
    val surface = Serelina.surface
    val outline = surface.insetOutline
    return background(surface.inset, shape)
        .then(if (outline == null) Modifier else Modifier.border(Sizes.hairline, outline, shape))
}
