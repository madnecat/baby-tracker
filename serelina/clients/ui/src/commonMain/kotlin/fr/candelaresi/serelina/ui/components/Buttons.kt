package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.DrawableResource

/**
 * Le bouton principal, plein. Un seul par écran ou par carte.
 *
 * [busy] : son action est en cours. Il garde sa couleur, ne réagit plus, et montre l'attente si elle dure. [detail] : ce
 * que fait l'appui, sur une seconde ligne (« démarre le minuteur »).
 */
@Composable
internal fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Sheet,
    enabled: Boolean = true,
    icon: DrawableResource? = null,
    busy: Boolean = false,
    detail: String? = null,
) = PillButton(
    text,
    onClick,
    modifier,
    size,
    enabled,
    ButtonLook(Serelina.colors.onPrimary, fill = Serelina.colors.primary),
    icon,
    busy,
    detail,
)

/** Le bouton secondaire : en contour, ou plein Indigo quand il est posé sur une carte Nuit. [busy] : comme [PrimaryButton]. */
@Composable
internal fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Sheet,
    enabled: Boolean = true,
    icon: DrawableResource? = null,
    busy: Boolean = false,
) {
    PillButton(text, onClick, modifier, size, enabled, secondaryLook(), icon, busy)
}

/** Un des grands boutons d'un choix unique (la couche). Choisi, il se remplit, comme une pastille. */
@Composable
internal fun ChoiceTile(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) = PressableBox(
    modifier.heightIn(min = 72.dp),
    if (selected) ButtonLook(Serelina.colors.onPrimary, fill = Serelina.colors.primary) else secondaryLook(),
    press = Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick),
    shape = Shapes.card,
    padding = PaddingValues(Space.s),
) { Text(text, style = Serelina.type.title, textAlign = TextAlign.Center) }

/** Le bouton rouge : seulement pour une action définitive (la liste est dans design-system.md, § 1). */
@Composable
internal fun AlertButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: ButtonSize = ButtonSize.Sheet,
    enabled: Boolean = true,
) = PillButton(text, onClick, modifier, size, enabled, ButtonLook(Serelina.colors.onAlert, fill = Serelina.colors.alert))

/** Un bouton sans fond ni contour : « Plus tard ». */
@Composable
internal fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = Serelina.colors.text,
    icon: DrawableResource? = null,
) = PressableBox(
    onClick,
    modifier.heightIn(min = Sizes.touch),
    ButtonLook(if (enabled) color else Serelina.colors.text3),
    enabled = enabled,
    padding = PaddingValues(horizontal = Space.s),
) { ButtonLabel(text, icon) }

/** Une icône seule, à toucher. [label] est ce que dit le lecteur d'écran : « Fermer ». */
@Composable
internal fun IconAction(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Serelina.colors.text,
) = PressableBox(onClick, modifier.size(Sizes.touch), ButtonLook(color)) { Icon(icon, label) }

/** Le très grand bouton des contractions (120 de haut). */
@Composable
internal fun GiantButton(text: String, hint: String, onClick: () -> Unit, modifier: Modifier = Modifier) = PressableBox(
    onClick,
    modifier.heightIn(min = 120.dp),
    ButtonLook(Serelina.colors.onPrimary, fill = Serelina.colors.primary),
    shape = Shapes.giant,
    padding = PaddingValues(Space.l),
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Text(text, style = Serelina.type.sheetTitle, textAlign = TextAlign.Center)
        Text(hint, style = Serelina.type.label, textAlign = TextAlign.Center)
    }
}

/** L'aspect d'un bouton : couleur du texte, fond et contour, tous deux facultatifs. */
internal data class ButtonLook(val content: Color, val fill: Color? = null, val line: Color? = null)

@Composable
private fun secondaryLook(): ButtonLook {
    val fill = Serelina.surface.secondaryFill
    val color = Serelina.colors.text
    return ButtonLook(color, fill, line = color.takeIf { fill == null })
}

/** Désactivé : un contour et un texte pâles, jamais un fond grisé. */
@Composable
private fun disabledLook() = ButtonLook(Serelina.colors.text3, line = Serelina.colors.line)

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    size: ButtonSize,
    enabled: Boolean,
    look: ButtonLook,
    icon: DrawableResource? = null,
    busy: Boolean = false,
    detail: String? = null,
) {
    PressableBox(
        { if (!busy) onClick() },
        modifier.heightIn(min = size.minHeight),
        if (enabled) look else disabledLook(),
        enabled = enabled,
        padding = PaddingValues(horizontal = size.sidePadding, vertical = Space.s),
    ) { 
        Waiting(busy) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ButtonLabel(text, icon, size.iconSize, size.large)
                if (detail != null) Text(detail, style = Serelina.type.caption, textAlign = TextAlign.Center)
            }
        }
    }
}

/** Le libellé, avec son icône devant s'il y en a une. [large] : voir [ButtonSize]. */
@Composable
private fun ButtonLabel(text: String, icon: DrawableResource?, iconSize: Dp = 18.dp, large: Boolean = false) = Row(
    horizontalArrangement = Arrangement.spacedBy(if (large) 10.dp else Space.s),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (icon != null) Icon(icon, label = null, size = iconSize)
    Text(text, style = if (large) Serelina.type.title else Serelina.type.button, textAlign = TextAlign.Center)
}

/** La base des boutons : un appui, une action. */
@Composable
internal fun PressableBox(
    onClick: () -> Unit,
    modifier: Modifier,
    look: ButtonLook,
    enabled: Boolean = true,
    shape: Shape = Shapes.pill,
    padding: PaddingValues = PaddingValues(),
    content: @Composable () -> Unit,
) = PressableBox(
    modifier,
    look,
    press = Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    shape = shape,
    padding = padding,
    content = content,
)

/** La forme, l'appui ([press]), puis le fond : dans cet ordre, voir FadeIndication. */
@Composable
internal fun PressableBox(
    modifier: Modifier,
    look: ButtonLook,
    press: Modifier,
    shape: Shape,
    padding: PaddingValues,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides look.content) {
        Box(
            modifier
                .clip(shape)
                .then(press)
                .then(if (look.fill == null) Modifier else Modifier.background(look.fill))
                .then(if (look.line == null) Modifier else Modifier.border(Sizes.buttonLine, look.line, shape))
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}
