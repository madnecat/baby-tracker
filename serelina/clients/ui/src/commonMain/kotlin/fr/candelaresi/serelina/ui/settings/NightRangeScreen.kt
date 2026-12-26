package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.CardLabel
import fr.candelaresi.serelina.ui.components.Wheel
import fr.candelaresi.serelina.ui.flow.OnDone
import fr.candelaresi.serelina.ui.flow.OwnsSending
import fr.candelaresi.serelina.ui.flow.SaveButton
import fr.candelaresi.serelina.ui.loading.NothingYet
import fr.candelaresi.serelina.ui.navigation.LocalInSidePane
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.SettingKind
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.night_end
import fr.candelaresi.serelina.ui.resources.night_example
import fr.candelaresi.serelina.ui.resources.night_intro
import fr.candelaresi.serelina.ui.resources.night_length
import fr.candelaresi.serelina.ui.resources.night_same
import fr.candelaresi.serelina.ui.resources.night_saved
import fr.candelaresi.serelina.ui.resources.night_start
import fr.candelaresi.serelina.ui.resources.settings_unreachable
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import fr.candelaresi.serelina.ui.time.durationText
import fr.candelaresi.serelina.ui.time.listTime
import kotlin.time.Duration.Companion.minutes
import kotlinx.datetime.LocalTime
import org.jetbrains.compose.resources.stringResource

/** Un choix par demi-heure, celui du serveur. */
private const val STEPS = 48

/** « Plage de nuit » (planche H6.4) : une seule pour tout le foyer. */
@Composable
internal fun NightRangeScreen(place: SettingsPlace) {
    val answer by place.household.reader.household.collectAsStateWithLifecycle()
    val saved = answer.value?.let { LocalTime.parse(it.nightStart) to LocalTime.parse(it.nightEnd) }
    // Gardées hors de l'écran : passer à côté de la liste le déplace. Changée par l'autre parent, on repart de la sienne.
    var start by rememberSaveable(saved?.first) { mutableIntStateOf(saved?.first?.halfHour ?: 0) }
    var end by rememberSaveable(saved?.second) { mutableIntStateOf(saved?.second?.halfHour ?: 0) }
    val form = place.settings.nightRange
    OwnsSending(form)
    val beside = LocalInSidePane.current
    var done by remember { mutableStateOf(false) }
    OnDone(form) { if (beside) done = true else place.navigator.back(Screen.Setting(SettingKind.NightRange)) }
    SettingScreen(place, SettingKind.NightRange) {
        CardLabel(stringResource(Res.string.night_intro))
        if (saved == null) return@SettingScreen NothingYet(answer.problem, place.household.reader::retry)
        val changed = halfHour(start) != saved.first || halfHour(end) != saved.second
        Card(Modifier.fillMaxWidth()) {
            NightWheels(start, { start = it }, end, { end = it })
            NightLength(halfHour(start), halfHour(end))
        }
        HintLine(stringResource(Res.string.night_example))
        DoneNote(stringResource(Res.string.night_saved).takeIf { done && !changed })
        SaveButton(
            form,
            { form.change(UpdateHouseholdRequest(nightStart = "${halfHour(start)}", nightEnd = "${halfHour(end)}")) },
            enabled = changed && start != end,
            unreachable = Res.string.settings_unreachable,
        )
    }
}

@Composable
private fun NightWheels(start: Int, onStart: (Int) -> Unit, end: Int, onEnd: (Int) -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(Space.s), Alignment.CenterVertically) {
    // Le soir commence loin de minuit : la roue du début va de midi à midi, pour l'avoir en son milieu.
    HalfHourWheel(stringResource(Res.string.night_start), start, onStart, first = STEPS / 2, Modifier.weight(1f))
    // Les libellés des roues disent déjà d'où à où.
    Text("→", Modifier.padding(top = Space.l).clearAndSetSemantics {}, color = Serelina.colors.text2, style = Serelina.type.title)
    HalfHourWheel(stringResource(Res.string.night_end), end, onEnd, first = 0, Modifier.weight(1f))
}

@Composable
private fun HalfHourWheel(label: String, value: Int, onSelect: (Int) -> Unit, first: Int, modifier: Modifier) = Column(modifier, Arrangement.spacedBy(Space.xs), Alignment.CenterHorizontally) {
    val times = remember(first) { List(STEPS) { listTime(halfHour((it + first) % STEPS)) } }
    CardLabel(label)
    Wheel(times, (value - first + STEPS) % STEPS, { onSelect((it + first) % STEPS) }, label)
}

/** « 12 h de nuit · de 19:00 à 07:00 ». */
@Composable
private fun NightLength(start: LocalTime, end: LocalTime) = Text(
    if (start == end) stringResource(Res.string.night_same)
    else stringResource(Res.string.night_length, durationText(((end.halfHour - start.halfHour + STEPS) % STEPS * 30).minutes), listTime(start), listTime(end)),
    Modifier.fillMaxWidth().padding(top = Space.xs),
    color = Serelina.colors.text2,
    textAlign = TextAlign.Center,
    style = Serelina.type.label,
)

private val LocalTime.halfHour get() = hour * 2 + minute / 30

private fun halfHour(index: Int) = LocalTime(index / 2, index % 2 * 30)
