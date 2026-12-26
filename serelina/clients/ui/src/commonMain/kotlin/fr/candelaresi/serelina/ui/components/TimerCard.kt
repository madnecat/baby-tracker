package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
 * La carte d'un minuteur qui tourne. [actions] : des boutons `ButtonSize.Card`, côte à côte tant qu'ils tiennent ([EqualRow]).
 * [choice] : ce qui se choisit pendant qu'il tourne, le côté d'une tétée. Au-dessus du
 * temps : juste sur les boutons, le choix rempli se confondrait avec « Arrêter ».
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
    choice: (@Composable () -> Unit)? = null,
    second: (@Composable () -> Unit)? = null,
    actionsModifier: Modifier = Modifier,
    actions: @Composable () -> Unit,
) = Card(modifier) {
    SplitRow(
        start = { TimerTitle(kind, title, it) },
        end = info?.let { { Text(info, color = Serelina.colors.text2, style = Serelina.type.label) } },
    )
    if (choice != null) Box(actionsModifier.padding(vertical = Space.xs)) { choice() }
    TimerText(time, Serelina.type.timer, if (paused) Serelina.colors.text3 else Serelina.colors.text)
    EqualRow(actionsModifier.padding(top = 6.dp), content = actions)
    Appearing(second) {
        Column(Modifier.padding(top = Space.xs), verticalArrangement = Arrangement.spacedBy(Space.m)) {
            ListDivider()
            it()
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
internal fun TimerTitle(kind: TimerKind, title: String, modifier: Modifier = Modifier) {
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DataMark(kind)
        Text(title, color = Serelina.colors.text2, style = Serelina.type.label)
    }
}
