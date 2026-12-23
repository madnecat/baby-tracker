package fr.candelaresi.serelina.ui.welcome

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.contract.PublicAnnouncement
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.components.IconAction
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_close
import fr.candelaresi.serelina.ui.resources.ic_info
import fr.candelaresi.serelina.ui.resources.ic_x
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** La bannière (planches H1.18 et H1.19). [color] et [line] : son texte et son contour ; sur le dégradé, du Crème. */
@Composable
internal fun AnnouncementBanner(
    announcement: PublicAnnouncement?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Serelina.colors.text,
    line: BorderStroke = BorderStroke(Sizes.buttonLine, Serelina.colors.text2),
    shape: Shape = Shapes.card,
) {
    // Garde le texte pendant que la bannière se referme.
    var last by remember { mutableStateOf<PublicAnnouncement?>(null) }
    announcement?.let { last = it }
    AnimatedVisibility(announcement != null, modifier) {
        Row(
            Modifier.fillMaxWidth().border(line, shape).padding(start = Space.m),
            Arrangement.spacedBy(Space.s),
        ) {
            Icon(Res.drawable.ic_info, label = null, Modifier.padding(top = 14.dp), size = Sizes.iconSmall, color = color)
            Text(last?.text.orEmpty(), Modifier.weight(1f).padding(vertical = 11.dp), color = color, style = Serelina.type.body)
            IconAction(Res.drawable.ic_x, stringResource(Res.string.action_close), onClose, color = color)
        }
    }
}
