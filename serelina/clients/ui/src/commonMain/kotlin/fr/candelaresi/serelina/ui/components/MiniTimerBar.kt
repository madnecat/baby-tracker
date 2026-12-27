package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.timer_stop
import fr.candelaresi.serelina.ui.theme.OnCard
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import org.jetbrains.compose.resources.stringResource

/**
 * Le minuteur replié, au-dessus de la barre d'onglets : la barre ouvre, le bouton rond arrête.
 *
 * Pas de `liveRegion` sur le temps, comme [TimerCard].
 */
@Composable
internal fun MiniTimerBar(
    kind: TimerKind,
    title: String,
    time: String,
    onClick: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    stopping: Boolean = false,
    paused: Boolean = false,
) {
    OnCard {
        Row(
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .cardSurface(Shapes.pill, onClick)
                .padding(start = 18.dp, top = 6.dp, end = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DataMark(kind)
            Text(title, Modifier.weight(1f), style = Serelina.type.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
            TimerText(time, Serelina.type.timerBar, if (paused) Serelina.colors.text3 else Serelina.colors.text)
            StopButton(onStop, stopping)
        }
    }
}

/** Le bouton rond qui arrête un minuteur, sans mener à Aujourd'hui. [busy] : l'arrêt est parti, comme pour [PrimaryButton]. */
@Composable
internal fun StopButton(onClick: () -> Unit, busy: Boolean = false) {
    val label = stringResource(Res.string.timer_stop)
    // La couleur du contenu donne aussi celle de l'onde.
    CompositionLocalProvider(LocalContentColor provides Serelina.colors.onPrimary) {
        Box(
            Modifier
                .size(44.dp)
                .clip(Shapes.pill)
                .clickable(role = Role.Button) { if (!busy) onClick() }
                .background(Serelina.colors.primary)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Waiting(busy) { Box(Modifier.size(14.dp).background(LocalContentColor.current, RoundedCornerShape(3.dp))) }
        }
    }
}
