package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.DataMark
import fr.candelaresi.serelina.ui.components.MiniTimerBar
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.components.insetSurface
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space

/** Un minuteur en cours, à rappeler hors d'Aujourd'hui. Deux au plus en même temps. */
internal data class RunningTimer(val kind: TimerKind, val title: String, val time: String)

private val ReminderShape = RoundedCornerShape(16.dp)

/** Compact et moyen : une mini-barre par minuteur, l'une sous l'autre. */
@Composable
internal fun MiniTimers(
    timers: List<RunningTimer>,
    onOpen: () -> Unit,
    onStop: (RunningTimer) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (timers.isEmpty()) return
    Column(modifier, Arrangement.spacedBy(Space.s)) {
        timers.forEach { MiniTimerBar(it.kind, it.title, it.time, onOpen, { onStop(it) }) }
    }
}

/** Large : le rappel dans la barre latérale. Il mène à Aujourd'hui, où sont les boutons (Ref-Navigation, § 2). */
@Composable
internal fun TimerReminders(timers: List<RunningTimer>, onOpen: () -> Unit) = timers.forEach { timer ->
    Column(
        Modifier.fillMaxWidth().clip(ReminderShape).clickable(role = Role.Button, onClick = onOpen)
            .insetSurface(ReminderShape).padding(horizontal = 14.dp, vertical = Space.m),
        Arrangement.spacedBy(2.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            DataMark(timer.kind)
            Text(timer.title, color = Serelina.colors.text2, style = Serelina.type.label)
        }
        Text(timer.time, style = Serelina.type.figure)
    }
}
