package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.DataMark
import fr.candelaresi.serelina.ui.components.MiniTimerBar
import fr.candelaresi.serelina.ui.components.StopButton
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.components.insetSurface
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.Chrono
import fr.candelaresi.serelina.ui.time.chronoText

/** Un minuteur en cours, à rappeler hors d'Aujourd'hui. Deux au plus en même temps. [id] : sa saisie. [stopping] : son arrêt est parti. */
@Immutable
internal data class RunningTimer(val id: String, val kind: TimerKind, val title: String, val chrono: Chrono, val stopping: Boolean = false)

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
        timers.forEach { MiniTimer(it, onOpen, { onStop(it) }) }
    }
}

@Composable
private fun MiniTimer(timer: RunningTimer, onOpen: () -> Unit, onStop: () -> Unit) =
    MiniTimerBar(timer.kind, timer.title, chronoText(timer.chrono), onOpen, onStop, stopping = timer.stopping, paused = timer.chrono.since == null)

/** Large : le rappel dans la barre latérale. Il mène à Aujourd'hui (Ref-Navigation, § 2) ; son bouton arrête, comme au téléphone. */
@Composable
internal fun TimerReminders(timers: List<RunningTimer>, onOpen: () -> Unit, onStop: (RunningTimer) -> Unit) =
    timers.forEach { TimerReminder(it, onOpen, { onStop(it) }) }

@Composable
private fun TimerReminder(timer: RunningTimer, onOpen: () -> Unit, onStop: () -> Unit) = Row(
    Modifier.fillMaxWidth().clip(ReminderShape).clickable(role = Role.Button, onClick = onOpen)
        .insetSurface(ReminderShape).padding(start = 14.dp, top = Space.m, end = Space.m, bottom = Space.m),
    Arrangement.spacedBy(Space.s),
    Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            DataMark(timer.kind)
            Text(timer.title, color = Serelina.colors.text2, style = Serelina.type.label)
        }
        Text(chronoText(timer.chrono), style = Serelina.type.figure)
    }
    StopButton(onStop, timer.stopping)
}
