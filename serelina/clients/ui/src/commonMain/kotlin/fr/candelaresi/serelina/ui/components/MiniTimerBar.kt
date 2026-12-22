package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import fr.candelaresi.serelina.ui.theme.Sizes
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
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val look = Serelina.colors.card
    val outline = look.outline
    val stop = stringResource(Res.string.timer_stop)
    OnCard {
        Row(
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(Shapes.pill)
                .clickable(role = Role.Button, onClick = onClick)
                .background(look.background)
                .then(if (outline == null) Modifier else Modifier.border(Sizes.hairline, outline, Shapes.pill))
                .padding(start = 18.dp, top = 6.dp, end = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DataMark(kind)
            Text(title, Modifier.weight(1f), style = Serelina.type.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
            TimerText(time, Serelina.type.sheetTitle.copy(fontFeatureSettings = "tnum"), Serelina.colors.text)
            Box(
                Modifier
                    .size(44.dp)
                    .clip(Shapes.pill)
                    .clickable(role = Role.Button, onClick = onStop)
                    .background(Serelina.colors.primary)
                    .semantics { contentDescription = stop },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(14.dp).background(Serelina.colors.onPrimary, RoundedCornerShape(3.dp)))
            }
        }
    }
}
