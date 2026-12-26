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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_chevron_down
import fr.candelaresi.serelina.ui.resources.ic_chevron_right
import fr.candelaresi.serelina.ui.resources.row_collapsed
import fr.candelaresi.serelina.ui.resources.row_expanded
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.theme.isLargeText
import fr.candelaresi.serelina.ui.theme.tabular
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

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
 *
 * [expanded] : la ligne ouvre un réglage dessous, au lieu de mener ailleurs ; son chevron regarde vers le bas. [chevron] :
 * faux pour une action qui n'ouvre qu'une question.
 *
 * [mark] : un rond ou un numéro, à la place de l'icône. [strong] : une action (« Ajouter un enfant »), en gras et sans
 * chevron. [pale] : une ligne qui ne sert plus (l'historique). [end] : un bouton ou un texte à droite, à la place du
 * chevron.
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
    mark: (@Composable () -> Unit)? = null,
    strong: Boolean = false,
    pale: Boolean = false,
    expanded: Boolean? = null,
    chevron: Boolean = true,
    end: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = Serelina.colors
    val state = expanded?.let { stringResource(if (it) Res.string.row_expanded else Res.string.row_collapsed) }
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
                        .then(if (selected) Modifier.background(colors.selected).semantics { this.selected = true } else Modifier)
                        .then(if (state != null) Modifier.semantics { stateDescription = state } else Modifier),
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
        if (mark != null) mark()
        else if (icon != null) RowMark { Icon(icon, label = null, size = 20.dp, color = if (destructive) colors.alert else colors.text) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text,
                color = if (destructive) colors.alertText else if (pale) colors.text2 else colors.text,
                style = if (strong) Serelina.type.button else Serelina.type.body,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail != null) Text(detail, color = colors.text2, style = Serelina.type.label)
            if (value != null && valueBelow) RowValue(value)
            if (valueBelow) end?.invoke()
        }
        if (value != null && !valueBelow) RowValue(value, Modifier.widthIn(max = ValueMaxWidth))
        if (!valueBelow) end?.invoke()
        if (onClick != null && chevron && !destructive && !strong && end == null) {
            // Déplié, le même chevron regarde vers le haut.
            val turned = Modifier.rotate(if (expanded == true) 180f else 0f)
            Icon(if (expanded == null) Res.drawable.ic_chevron_right else Res.drawable.ic_chevron_down, label = null, turned, size = 18.dp, color = colors.text3)
        }
    }
}

/** Un bouton au bout d'une ligne (« Annuler »), décalé de sa marge : le mot s'aligne sur les chevrons. [spoken] : dit aussi de quelle ligne. */
@Composable
internal fun RowAction(text: String, spoken: String, onClick: () -> Unit, enabled: Boolean = true) =
    TextAction(text, onClick, Modifier.offset(x = Space.s).semantics { contentDescription = spoken }, enabled)

/** Le cadre en tête d'une ligne : une icône, ou un numéro. [filled] : mis en évidence. */
@Composable
internal fun RowMark(filled: Boolean = false, content: @Composable () -> Unit) =
    Box(Modifier.size(36.dp).then(if (filled) Modifier.background(Serelina.colors.primary, IconFrame) else Modifier.insetSurface(IconFrame)), Alignment.Center) { content() }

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
