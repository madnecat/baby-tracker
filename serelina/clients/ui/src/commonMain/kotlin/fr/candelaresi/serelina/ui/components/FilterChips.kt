package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_check
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

/** Ce que la zone à toucher dépasse au-dessus et au-dessous de la pastille : 48 en tout. */
private val TouchBleed = 9.dp

/** Les pastilles d'un filtre, plus petites que celles d'une saisie (planches H3.1 à H3.4). Une ligne, qui défile. */
@Composable
internal fun FilterChips(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.horizontalScroll(rememberScrollState()).selectableGroup(), Arrangement.spacedBy(6.dp), content = content)

/** [several] : plusieurs pastilles peuvent être choisies ; une coche le dit. */
@Composable
internal fun FilterChip(text: String, selected: Boolean, several: Boolean = false, onClick: () -> Unit) {
    val colors = Serelina.colors
    val touches = remember { MutableInteractionSource() }
    val press = if (several) Modifier.toggleable(selected, touches, indication = null, role = Role.Checkbox) { onClick() }
    else Modifier.selectable(selected, touches, indication = null, role = Role.RadioButton, onClick = onClick)
    CompositionLocalProvider(LocalContentColor provides if (selected) colors.onPrimary else colors.text) {
        Row(
            Modifier.bleedVertically().then(press).padding(vertical = TouchBleed)
                .clip(Shapes.pill).indication(touches, LocalIndication.current)
                .then(if (selected) Modifier.background(colors.primary) else Modifier.border(Sizes.hairline, colors.line, Shapes.pill))
                .padding(horizontal = Space.m, vertical = 6.dp),
            Arrangement.spacedBy(6.dp),
            Alignment.CenterVertically,
        ) {
            if (several && selected) Icon(Res.drawable.ic_check, label = null, size = Sizes.iconSmall)
            Text(text, style = Serelina.type.labelStrong, maxLines = 1)
        }
    }
}

/** Déborde de [TouchBleed] en haut et en bas, sans prendre de place dans la page. */
private fun Modifier.bleedVertically() = layout { content, constraints ->
    val bleed = TouchBleed.roundToPx()
    val placed = content.measure(constraints.copy(minHeight = 0))
    layout(placed.width, placed.height - 2 * bleed) { placed.place(0, -bleed) }
}
