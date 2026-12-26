package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes

/** Une pilule tant que les segments sont sur une ligne, un cadre arrondi quand ils s'empilent. */
private val Track = RoundedCornerShape(22.dp)

/**
 * Le sélecteur segmenté des zooms et des périodes : toujours un segment choisi.
 *
 * [fill] : les segments se partagent toute la largeur à parts égales si possible, sans marge de trop, et passent l'un sous l'autre si un libellé n'y
 * tient plus ([EqualRow]). [small] : plus discret, en tête d'un écran (planche H3.1).
 */
@Composable
internal fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
    small: Boolean = false,
) {
    val track = modifier.selectableGroup().border(Sizes.hairline, Serelina.colors.line, Track).padding(3.dp)
    val segments = @Composable {
        options.forEachIndexed { index, option ->
            Segment(option, index == selectedIndex, PaddingValues(if (fill) 6.dp else 14.dp, if (small) 6.dp else if (fill) 9.dp else 8.dp), if (small) Serelina.type.labelStrong else Serelina.type.button) { onSelect(index) }
        }
    }
    if (fill) {
        EqualRow(track, gap = 2.dp, flexible = true) { segments() }
    } else {
        Row(track, horizontalArrangement = Arrangement.spacedBy(2.dp)) { segments() }
    }
}

@Composable
private fun Segment(text: String, selected: Boolean, padding: PaddingValues, style: TextStyle, onClick: () -> Unit) {
    val colors = Serelina.colors
    // La couleur du contenu donne aussi celle de l'onde.
    CompositionLocalProvider(LocalContentColor provides if (selected) colors.onPrimary else colors.text2) {
        Box(
            Modifier
                .clip(Shapes.pill)
                .selectable(selected, role = Role.Tab, onClick = onClick)
                .then(if (selected) Modifier.background(colors.primary) else Modifier)
                .padding(padding),
            contentAlignment = Alignment.Center,
        ) { Text(text, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}
