package fr.candelaresi.serelina.ui.opening

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.APPEAR_MILLIS
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.opening_updating
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/** « Mise à jour… », par-dessus l'ancien écran : bien visible, sans rien déplacer. */
@Composable
internal fun UpdatingNote(visible: Boolean, modifier: Modifier = Modifier) =
    AnimatedVisibility(visible, modifier, enter = fadeIn(tween(APPEAR_MILLIS)), exit = fadeOut(tween(APPEAR_MILLIS))) {
        val colors = Serelina.colors
        // Plein Crème, il éblouirait dans le noir.
        val fill = if (colors.isDark) colors.card.background else colors.primary
        // Un filet : dans le noir, elle a la couleur des cartes qu'elle recouvre.
        val line = if (colors.isDark) Modifier.border(1.dp, colors.line, Shapes.pill) else Modifier
        Box(
            Modifier.padding(Space.m).background(fill, Shapes.pill).then(line).heightIn(min = 44.dp).padding(horizontal = Space.l, vertical = Space.s)
                .semantics { liveRegion = LiveRegionMode.Polite },
            Alignment.Center,
        ) {
            Text(stringResource(Res.string.opening_updating), color = if (colors.isDark) colors.text else colors.onPrimary, style = Serelina.type.label)
        }
    }
