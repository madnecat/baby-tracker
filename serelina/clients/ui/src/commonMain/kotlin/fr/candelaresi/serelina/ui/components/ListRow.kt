package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.isLargeText
import fr.candelaresi.serelina.ui.theme.tabular
import org.jetbrains.compose.resources.DrawableResource

private val IconFrame = RoundedCornerShape(10.dp)

// Au-delà, la valeur est coupée : elle ne doit pas écraser le libellé de la ligne.
private val ValueMaxWidth = 160.dp

/** Une carte faite de [ListRow] : les lignes se touchent, un filet entre deux. */
@Composable
internal fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = OnCard {
    Column(modifier.cardSurface(Shapes.card).padding(horizontal = Space.l, vertical = Space.xs), content = content)
}

/**
 * Une ligne de liste, à poser dans une [ListCard]. Un seul arrêt du lecteur d'écran.
 *
 * [destructive] : en rouge, sans chevron. [divider] : un filet en bas, à mettre sur toutes les lignes sauf la
 * dernière. [selected] : la ligne dont le détail est affiché à côté (tablette, ordinateur).
 */
@Composable
internal fun ListRow(
    text: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    value: String? = null,
    icon: DrawableResource? = null,
    destructive: Boolean = false,
    divider: Boolean = false,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = Serelina.colors
    // En grand texte, la valeur passe sous le libellé : côte à côte, ils se couperaient.
    val valueBelow = isLargeText
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.row)
            .then(
                // Sans clic, `mergeDescendants` regroupe les textes, comme `clickable` le fait de lui-même.
                if (onClick == null) Modifier.semantics(mergeDescendants = true) {}
                else Modifier.pressArea(
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                        .then(if (selected) Modifier.background(colors.selected).semantics { this.selected = true } else Modifier),
                ),
            )
            .drawBehind {
                if (divider) {
                    val line = Sizes.hairline.toPx()
                    drawRect(colors.line, Offset(0f, size.height - line), Size(size.width, line))
                }
            }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Box(Modifier.size(36.dp).insetSurface(IconFrame), contentAlignment = Alignment.Center) {
                Icon(icon, label = null, size = 20.dp, color = if (destructive) colors.alert else colors.text)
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
            if (value != null && valueBelow) RowValue(value)
        }
        if (value != null && !valueBelow) RowValue(value, Modifier.widthIn(max = ValueMaxWidth))
        if (onClick != null && !destructive) {
            Icon(Res.drawable.ic_chevron_right, label = null, size = 18.dp, color = colors.text3)
        }
    }
}

@Composable
private fun RowValue(value: String, modifier: Modifier = Modifier) = Text(
    value,
    modifier,
    color = Serelina.colors.text2,
    style = Serelina.type.body.tabular(),
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

/** Un filet seul, entre deux blocs d'une carte. Entre deux [ListRow], prendre leur `divider`. */
@Composable
internal fun ListDivider() {
    Box(Modifier.fillMaxWidth().height(Sizes.hairline).background(Serelina.colors.line))
}
