package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes
import fr.candelaresi.serelina.ui.theme.Space

/**
 * Une pastille à choisir. Choisie, elle se remplit de la couleur du texte.
 *
 * [role] : `RadioButton` pour un choix unique, `Checkbox` quand plusieurs pastilles peuvent être choisies.
 */
@Composable
internal fun ChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: Role = Role.RadioButton,
) {
    val colors = Serelina.colors
    // Désactivée : jamais de fond ; le contour plus soutenu dit encore laquelle est choisie.
    val look = when {
        !enabled -> Modifier.border(Sizes.hairline, if (selected) colors.text3 else colors.line, Shapes.pill)
        selected -> Modifier.background(colors.primary)
        else -> Modifier.border(Sizes.hairline, colors.line, Shapes.pill)
    }
    val content = when {
        !enabled -> colors.text3
        selected -> colors.onPrimary
        else -> colors.text
    }
    // La couleur du contenu donne aussi celle de l'onde.
    CompositionLocalProvider(LocalContentColor provides content) {
        Box(
            modifier
                .clip(Shapes.pill)
                .selectable(selected, enabled = enabled, role = role, onClick = onClick)
                .then(look)
                .padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) { Text(text, style = Serelina.type.button, textAlign = TextAlign.Center) }
    }
}

/**
 * Des pastilles dont une seule est choisie, ou aucune. Elles passent à la ligne quand la place manque.
 *
 * Toucher la pastille déjà choisie rappelle [onSelect] avec son index : à l'écran de décider s'il la désélectionne.
 */
@Composable
internal fun SingleChoiceChips(
    options: List<String>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        verticalArrangement = Arrangement.spacedBy(Space.s),
    ) {
        options.forEachIndexed { index, option ->
            ChoiceChip(option, selected = index == selectedIndex, onClick = { onSelect(index) })
        }
    }
}
