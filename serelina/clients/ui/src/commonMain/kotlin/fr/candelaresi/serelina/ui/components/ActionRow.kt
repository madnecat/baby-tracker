package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.isLargeText
import org.jetbrains.compose.resources.DrawableResource

/**
 * Une ligne de liste avec un bouton à droite, à poser dans une [ListCard] : la ligne ouvre le détail, le bouton agit tout
 * de suite. [action] : un bouton `ButtonSize.Card` ; `null` : la ligne est pâle, et [note] dit ce qu'on attend.
 */
@Composable
internal fun ActionRow(
    icon: DrawableResource,
    text: String,
    detail: String,
    onClick: () -> Unit,
    note: String? = null,
    divider: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) = Column {
    val colors = Serelina.colors
    val content = if (note == null) colors.text else colors.text2
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).pressArea(Modifier.clickable(role = Role.Button, onClick = onClick)).padding(vertical = Space.s),
        Arrangement.spacedBy(10.dp),
        Alignment.CenterVertically,
    ) {
        Icon(icon, label = null, size = 20.dp, color = content)
        Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
            Text(text, color = content, style = Serelina.type.button)
            Text(detail, color = colors.text2, style = Serelina.type.label)
            // En grand texte, à côté, le bouton couperait le nom.
            if (isLargeText) End(note, action)
        }
        if (!isLargeText) End(note, action)
        Icon(Res.drawable.ic_chevron_right, label = null, size = 18.dp, color = colors.text3)
    }
    if (divider) ListDivider()
}

@Composable
private fun End(note: String?, action: (@Composable () -> Unit)?) {
    if (note != null) Text(note, style = Serelina.type.labelStrong)
    action?.invoke()
}
