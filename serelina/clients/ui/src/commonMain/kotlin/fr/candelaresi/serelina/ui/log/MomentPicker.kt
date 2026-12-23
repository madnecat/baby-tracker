package fr.candelaresi.serelina.ui.log

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.components.Wheel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.log_hours_ago
import fr.candelaresi.serelina.ui.resources.log_minutes_ago
import fr.candelaresi.serelina.ui.resources.log_now
import fr.candelaresi.serelina.ui.resources.log_other
import fr.candelaresi.serelina.ui.resources.log_when
import fr.candelaresi.serelina.ui.resources.log_yesterday
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.time.currentMinute
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.nullable
import org.jetbrains.compose.resources.stringResource

/**
 * « Quand » : les pastilles, et la roue des heures qu'ouvre « Autre… ». [title] : au-dessus. [choices] : en minutes avant
 * maintenant. [text] : ce qu'écrit chaque pastille.
 */
@Composable
internal fun MomentPicker(
    moment: Moment?,
    onChange: (Moment) -> Unit,
    title: String = stringResource(Res.string.log_when),
    choices: List<Int> = Moment.When,
    text: @Composable (Int) -> String = { momentText(it) },
) = Column(verticalArrangement = Arrangement.spacedBy(Space.m)) {
    GroupName(title)
    val now = currentMinute()
    val other = moment is Moment.At
    // Sans écart entre les pastilles et la roue : fermée, elle ne doit rien ajouter.
    Column {
        SingleChoiceChips(
            choices.map { text(it) } + stringResource(Res.string.log_other),
            if (other) choices.size else (moment as? Moment.Ago)?.let { choices.indexOf(it.minutes) },
            { index ->
                val minutes = choices.getOrNull(index)
                if (minutes != null) onChange(Moment.Ago(minutes))
                // La roue part de ce qui était choisi.
                else if (!other) onChange(Moment.At(Moment.wheelTimes((moment ?: Moment.Now).at(now)).last()))
            },
        )
        Appearing(moment as? Moment.At) { TimeWheel(it.time, title, Modifier.padding(top = Space.m)) { time -> if (other) onChange(Moment.At(time)) } }
    }
}

@Composable
private fun momentText(minutes: Int): String = when {
    minutes == 0 -> stringResource(Res.string.log_now)
    minutes % 60 == 0 -> stringResource(Res.string.log_hours_ago, minutes / 60)
    else -> stringResource(Res.string.log_minutes_ago, minutes)
}

/** « hier 23:40 », « 0:05 » : les dernières 24 heures, de 5 en 5 minutes. */
@Composable
private fun TimeWheel(selected: Instant, label: String, modifier: Modifier, onPick: (Instant) -> Unit) {
    val clock = LocalHouseholdClock.current
    // Fixée à l'ouverture : les heures ne doivent pas glisser sous le doigt quand la minute change.
    val times = remember { Moment.wheelTimes(clock.now()) }
    val yesterday = stringResource(Res.string.log_yesterday, "%")
    val labels = remember(yesterday) {
        val today = clock.today()
        times.map { time ->
            val local = clock.local(time)
            listTime(local.time).let { if (local.date == today) it else yesterday.replace("%", it) }
        }
    }
    val step = times[1] - times[0]
    Wheel(labels, ((selected - times.first()) / step).roundToInt().coerceIn(times.indices), { onPick(times[it]) }, label, modifier.padding(horizontal = 30.dp))
}

/** Le moment choisi, gardé quand on tourne le téléphone. */
@Composable
internal fun rememberMoment(): MutableState<Moment> = rememberSerializable(stateSerializer = Moment.serializer()) { mutableStateOf(Moment.Now) }

/** Pareil, sans moment choisi d'office. */
@Composable
internal fun rememberOptionalMoment(): MutableState<Moment?> = rememberSerializable(stateSerializer = Moment.serializer().nullable) { mutableStateOf(null) }
