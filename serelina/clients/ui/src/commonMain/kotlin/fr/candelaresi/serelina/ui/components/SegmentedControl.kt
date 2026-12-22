package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Sizes

/** Une pilule tant que les segments sont sur une ligne, un cadre arrondi quand ils s'empilent. */
private val Track = RoundedCornerShape(22.dp)

/**
 * Le sélecteur segmenté des zooms et des périodes : toujours un segment choisi.
 *
 * [fill] : les segments se partagent toute la largeur à parts égales, et passent l'un sous l'autre si un libellé n'y
 * tient plus ([EqualRow]).
 */
@Composable
internal fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    val colors = Serelina.colors
    val track = modifier.selectableGroup().border(Sizes.hairline, colors.line, Track).padding(3.dp)
    val segments = @Composable {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            Box(
                Modifier
                    .clip(Shapes.pill)
                    .selectable(selected, role = Role.Tab) { onSelect(index) }
                    .then(if (selected) Modifier.background(colors.primary) else Modifier)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    option,
                    color = if (selected) colors.onPrimary else colors.text2,
                    style = Serelina.type.button,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
    if (fill) {
        EqualRow(track, gap = 2.dp) { segments() }
    } else {
        Row(track, horizontalArrangement = Arrangement.spacedBy(2.dp)) { segments() }
    }
}
