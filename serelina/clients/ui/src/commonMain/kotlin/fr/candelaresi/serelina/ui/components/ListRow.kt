package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource

private val IconFrame = RoundedCornerShape(10.dp)

// Au-delà, la valeur est coupée : elle ne doit pas écraser le libellé de la ligne.
private val ValueMaxWidth = 160.dp

/** Une ligne de liste, un seul arrêt du lecteur d'écran. [destructive] : sans carré ni chevron, en rouge. */
@Composable
internal fun ListRow(
    text: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    value: String? = null,
    icon: DrawableResource? = null,
    destructive: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = Serelina.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.row)
            .then(
                // Sans clic, `mergeDescendants` regroupe les textes, comme `clickable` le fait de lui-même.
                if (onClick == null) Modifier.semantics(mergeDescendants = true) {}
                else Modifier.clickable(role = Role.Button, onClick = onClick),
            )
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            if (destructive) {
                Icon(icon, label = null, size = 20.dp, color = colors.alert)
            } else {
                Box(Modifier.size(36.dp).insetSurface(IconFrame), contentAlignment = Alignment.Center) {
                    Icon(icon, label = null, size = 20.dp)
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text,
                color = if (destructive) colors.alertText else colors.text,
                style = Serelina.type.body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) Text(detail, color = colors.text2, style = Serelina.type.label)
        }
        if (value != null) {
            Text(
                value,
                Modifier.widthIn(max = ValueMaxWidth),
                color = colors.text2,
                style = Serelina.type.body.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onClick != null && !destructive) {
            Icon(Res.drawable.ic_chevron_right, label = null, size = 18.dp, color = colors.text3)
        }
    }
}

/** Le filet entre deux lignes. */
@Composable
internal fun ListDivider() {
    Box(Modifier.fillMaxWidth().height(Sizes.hairline).background(Serelina.colors.line))
}
