package fr.candelaresi.serelina.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_check
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

/**
 * La case à cocher et son libellé : toute la ligne se touche.
 *
 * [longText] : pour une phrase entière (un consentement), en plus petit et alignée en haut de la case.
 */
@Composable
internal fun Checkbox(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    longText: Boolean = false,
) = Checkbox(AnnotatedString(text), checked, onCheckedChange, modifier, enabled, longText)

/** Le même, avec des liens dans le texte : toucher un lien l'ouvre, toucher le reste coche. */
@Composable
internal fun Checkbox(
    text: AnnotatedString,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    longText: Boolean = false,
) {
    val colors = Serelina.colors
    Row(
        modifier
            .heightIn(min = Sizes.touch)
            .pressArea(
                Modifier.toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onCheckedChange),
            )
            .padding(vertical = if (longText) Space.m else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = if (longText) Alignment.Top else Alignment.CenterVertically,
    ) {
        val box = when {
            !enabled -> Modifier.border(Sizes.buttonLine, if (checked) colors.text3 else colors.line, Shapes.small)
            checked -> Modifier.background(colors.primary)
            else -> Modifier.border(Sizes.buttonLine, colors.checkboxLine, Shapes.small)
        }
        Box(Modifier.size(24.dp).clip(Shapes.small).then(box), contentAlignment = Alignment.Center) {
            if (checked) {
                val tint = if (enabled) colors.onPrimary else colors.text3
                Icon(Res.drawable.ic_check, label = null, size = Sizes.iconSmall, color = tint)
            }
        }
        Text(
            text,
            // La première ligne se lit au milieu de la case.
            if (longText) Modifier.padding(top = 3.dp) else Modifier,
            color = if (enabled) colors.text else colors.text3,
            style = if (longText) Serelina.type.label else Serelina.type.body,
        )
    }
}

/** L'interrupteur seul. Quand un texte l'accompagne, prendre [SwitchRow]. */
@Composable
internal fun Switch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = SwitchDrawing(
    checked,
    enabled,
    modifier
        .clip(Shapes.pill)
        .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
)

/** Une ligne de réglage : toute la ligne est l'interrupteur, en un seul arrêt du lecteur d'écran. */
@Composable
internal fun SwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    enabled: Boolean = true,
) {
    val colors = Serelina.colors
    Row(
        modifier
            .heightIn(min = Sizes.row)
            .pressArea(
                Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
            )
            // La marge ne sert que si le texte dépasse la hauteur minimale.
            .padding(vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(text, color = if (enabled) colors.text else colors.text3, style = Serelina.type.body)
            if (detail != null) {
                Text(detail, color = if (enabled) colors.text2 else colors.text3, style = Serelina.type.label)
            }
        }
        SwitchDrawing(checked, enabled)
    }
}

/** Le dessin de l'interrupteur, sans action : c'est [modifier] qui en donne une, ou la ligne autour. */
@Composable
private fun SwitchDrawing(checked: Boolean, enabled: Boolean, modifier: Modifier = Modifier) {
    val colors = Serelina.colors
    val x by animateDpAsState(if (checked) 23.dp else 3.dp)
    val track = when {
        !enabled -> Modifier.border(Sizes.hairline, if (checked) colors.text3 else colors.line, Shapes.pill)
        checked -> Modifier.background(colors.primary, Shapes.pill)
        else -> Modifier.background(colors.switchOff, Shapes.pill)
    }
    val thumb = when {
        enabled -> colors.onPrimary
        checked -> colors.text3
        else -> colors.line
    }
    Box(modifier.size(width = 52.dp, height = 32.dp).then(track)) {
        Box(
            Modifier
                // Position lue au placement : l'animation ne recompose pas à chaque image.
                .offset { IntOffset(x.roundToPx(), 3.dp.roundToPx()) }
                .size(26.dp)
                .background(thumb, Shapes.pill),
        )
    }
}
