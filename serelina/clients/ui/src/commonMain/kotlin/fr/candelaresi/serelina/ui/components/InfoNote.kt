package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_history
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource

/** Un encart : d'où vient une valeur pré-remplie, ou une précision ([icon] dit de quel genre). */
@Composable
internal fun InfoNote(text: String, modifier: Modifier = Modifier, icon: DrawableResource = Res.drawable.ic_history) {
    Row(
        modifier.fillMaxWidth().insetSurface(Shapes.field).padding(horizontal = Space.m, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        Icon(icon, label = null, size = Sizes.iconSmall, color = Serelina.colors.text2)
        Text(text, color = Serelina.colors.text2, style = Serelina.type.label)
    }
}
