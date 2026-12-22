package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space

/**
 * La carte d'un minuteur qui tourne. [actions] : des boutons `ButtonSize.Card`, chacun en `weight(1f)`.
 * [second] : un autre minuteur en même temps, d'ordinaire un [SecondTimer].
 *
 * Le temps n'est volontairement pas une `liveRegion` (l'`aria-live` du web) : le lecteur d'écran parlerait à chaque
 * seconde. Il se lit quand on le touche.
 */
@Composable
internal fun TimerCard(
    kind: TimerKind,
    title: String,
    time: String,
    modifier: Modifier = Modifier,
    info: String? = null,
    paused: Boolean = false,
    second: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit,
) = Card(modifier) {
    SplitRow(
        start = { TimerTitle(kind, title, it) },
        end = info?.let { { Text(info, color = Serelina.colors.text2, style = Serelina.type.label) } },
    )
    TimerText(time, Serelina.type.timer, if (paused) Serelina.colors.text3 else Serelina.colors.text)
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s),
        content = actions,
    )
    if (second != null) {
        Column(Modifier.padding(top = Space.xs), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            ListDivider()
            second()
        }
    }
}

/** La version compacte d'un minuteur, avec son action à droite. Pas de `liveRegion`, comme [TimerCard]. */
@Composable
internal fun SecondTimer(
    kind: TimerKind,
    title: String,
    time: String,
    action: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            TimerTitle(kind, title)
            TimerText(time, Serelina.type.timerSmall, Serelina.colors.text)
        }
        action()
    }
}

/** Un chrono : toujours sur une ligne, il rétrécit plutôt que de se couper. */
@Composable
internal fun TimerText(time: String, style: TextStyle, color: Color) {
    BasicText(
        time,
        // Interligne en `em` : il suit la taille quand le chrono rétrécit.
        style = style.copy(color = color, lineHeight = 1.1.em),
        softWrap = false,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize, stepSize = 1.sp),
    )
}

@Composable
private fun TimerTitle(kind: TimerKind, title: String, modifier: Modifier = Modifier) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DataMark(kind)
        Text(title, color = Serelina.colors.text2, style = Serelina.type.label)
    }
}
