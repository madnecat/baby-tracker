package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.theme.Serelina
import org.jetbrains.compose.resources.DrawableResource

/** Un chemin à prendre : toute la carte se touche, et le lecteur d'écran la lit d'un bloc. */
@Composable
internal fun ChoiceCard(
    icon: DrawableResource,
    title: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = Card(modifier.fillMaxWidth(), onClick) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, label = null, size = 28.dp)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(title, style = Serelina.type.title)
            Text(detail, color = Serelina.colors.text2, style = Serelina.type.label)
        }
        Icon(Res.drawable.ic_chevron_right, label = null, size = 18.dp, color = Serelina.colors.text3)
    }
}
