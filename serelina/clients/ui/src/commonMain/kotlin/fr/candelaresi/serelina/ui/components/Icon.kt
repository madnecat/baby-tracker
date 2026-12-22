package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import fr.candelaresi.serelina.ui.theme.Sizes
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import androidx.compose.material3.Icon as MaterialIcon

/**
 * Une icône de la charte (`Res.drawable.ic_…`, faites par clients/ui/tools/icones.py), de la couleur du texte.
 *
 * [label] est lu par le lecteur d'écran. `null` quand un texte à côté dit déjà la même chose.
 */
@Composable
internal fun Icon(
    icon: DrawableResource,
    label: String?,
    modifier: Modifier = Modifier,
    size: Dp = Sizes.icon,
    color: Color = LocalContentColor.current,
) = MaterialIcon(painterResource(icon), label, modifier.size(size), tint = color)
