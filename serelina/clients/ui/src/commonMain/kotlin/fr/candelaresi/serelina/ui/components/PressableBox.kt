package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes

/** L'aspect d'un bouton : couleur du texte, fond et contour, tous deux facultatifs. */
internal data class ButtonLook(val content: Color, val fill: Color? = null, val line: Color? = null)

/** La base des boutons : un appui, une action. */
@Composable
internal fun PressableBox(
    onClick: () -> Unit,
    modifier: Modifier,
    look: ButtonLook,
    enabled: Boolean = true,
    shape: Shape = Shapes.pill,
    padding: PaddingValues = PaddingValues(),
    content: @Composable () -> Unit,
) = PressableBox(
    modifier,
    look,
    press = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    shape = shape,
    padding = padding,
    content = content,
)

/** La forme, l'appui ([press]), puis le fond : dans cet ordre, voir FadeIndication. */
@Composable
internal fun PressableBox(
    modifier: Modifier,
    look: ButtonLook,
    press: Modifier,
    shape: Shape,
    padding: PaddingValues,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides look.content) {
        Box(
            modifier
                .clip(shape)
                .then(press)
                .then(if (look.fill == null) Modifier else Modifier.background(look.fill))
                .then(if (look.line == null) Modifier else Modifier.border(Sizes.buttonLine, look.line, shape))
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}
