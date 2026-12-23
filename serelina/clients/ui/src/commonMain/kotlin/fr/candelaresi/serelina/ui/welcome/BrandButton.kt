package fr.candelaresi.serelina.ui.welcome

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Waiting
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

/** La forme et l'appui des boutons de l'app, aux couleurs de la marque : le dégradé est hors des thèmes. */
@Composable
internal fun BrandButton(
    text: String,
    onClick: () -> Unit,
    fill: Color,
    content: Color,
    line: Color? = null,
    busy: Boolean = false,
) = CompositionLocalProvider(LocalContentColor provides content) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(Shapes.pill)
            .clickable(role = Role.Button) { if (!busy) onClick() }
            .background(fill)
            .then(if (line == null) Modifier else Modifier.border(Sizes.buttonLine, line, Shapes.pill))
            .padding(horizontal = Space.l, vertical = Space.s),
        Alignment.Center,
    ) { Waiting(busy) { Text(text, style = Serelina.type.button, textAlign = TextAlign.Center) } }
}
