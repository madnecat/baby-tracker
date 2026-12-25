package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import org.jetbrains.compose.resources.DrawableResource

/** Un petit bouton rond, « + » ou « − » : 32 à l'écran, 48 sous le doigt. [label] : ce que dit le lecteur d'écran. */
@Composable
internal fun RoundAction(icon: DrawableResource, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    val colors = Serelina.colors
    val fill = Serelina.surface.secondaryFill.takeIf { enabled }
    val touches = remember { MutableInteractionSource() }
    Box(
        // Il est au bord de la carte : sa cible déborde dans la marge.
        Modifier.offset(x = 8.dp).size(Sizes.touch).clickable(touches, indication = null, enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        Alignment.Center,
    ) {
        Box(
            Modifier.size(32.dp).clip(Shapes.pill).indication(touches, LocalIndication.current)
                .then(if (fill != null) Modifier.background(fill) else Modifier.border(Sizes.buttonLine, if (enabled) colors.text else colors.line, Shapes.pill)),
            Alignment.Center,
        ) { Icon(icon, label = null, size = 18.dp, color = if (enabled) colors.text else colors.text3) }
    }
}
