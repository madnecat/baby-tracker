package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.ui.components.Icon
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/**
 * Le libellé d'un onglet grandit peu avec le texte du téléphone : cinq colonnes ne laissent pas la place, et un libellé
 * coupé se lit moins bien qu'un petit. Les barres d'onglets d'Apple font de même.
 */
private const val MAX_LABEL_SCALE = 1.1f

/** Ce qu'il reste d'un onglet la nuit : « toujours là, presque invisible » (planche H1.5). */
private const val FADED = 0.55f

/**
 * Un onglet, icône au-dessus du libellé : dans la barre du téléphone, et dans le rail avec son voile ([veil]).
 * [faded] : l'icône seule, pâle, un peu moins pour l'onglet affiché ; le libellé reste pour le lecteur d'écran.
 */
@Composable
internal fun StackedTab(
    tab: Tab,
    selected: Boolean,
    onClick: () -> Unit,
    idle: Color,
    modifier: Modifier = Modifier,
    veil: Boolean = false,
    faded: Boolean = false,
) {
    val color = when {
        // La nuit, l'onglet affiché ressort à peine, comme le +.
        faded -> if (selected) Serelina.colors.text2 else idle.copy(alpha = idle.alpha * FADED)
        selected -> Serelina.colors.text
        else -> idle
    }
    val label = stringResource(tab.label)
    val touches = remember { MutableInteractionSource() }
    Column(
        modifier.clip(Shapes.field)
            .selectable(selected, touches, if (veil) null else LocalIndication.current, role = Role.Tab, onClick = onClick)
            .padding(vertical = Space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (veil) Space.xs else 3.dp, Alignment.CenterVertically),
    ) {
        if (veil) {
            Box(
                // Le survol et l'appui prennent la forme du voile de l'onglet choisi.
                Modifier.size(56.dp, 32.dp).clip(Shapes.pill).indication(touches, LocalIndication.current)
                    .then(if (selected) Modifier.background(Serelina.colors.selected, Shapes.pill) else Modifier),
                contentAlignment = Alignment.Center,
            ) { Icon(tab.icon, label = null, color = color) }
        } else {
            Icon(tab.icon, label = label.takeIf { faded }, color = color)
        }
        if (faded) return@Column
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(MAX_LABEL_SCALE)),
        ) {
            Text(
                label,
                color = color,
                style = Serelina.type.caption.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                // À 320 de large, « Aujourd'hui » dépasse sa colonne d'un rien : il rétrécit au lieu d'être coupé.
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = Serelina.type.caption.fontSize, stepSize = 0.25.sp),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Un onglet de la barre latérale : une ligne, icône puis libellé. */
@Composable
internal fun RowTab(tab: Tab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = if (selected) Serelina.colors.text else Serelina.colors.text2
    Row(
        modifier.fillMaxWidth().heightIn(min = 44.dp).clip(Shapes.pill)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .then(if (selected) Modifier.background(Serelina.colors.selected) else Modifier)
            .padding(horizontal = 14.dp, vertical = Space.s),
        horizontalArrangement = Arrangement.spacedBy(Space.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tab.icon, label = null, size = 22.dp, color = color)
        Text(
            stringResource(tab.label),
            color = color,
            style = Serelina.type.button.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
        )
    }
}
