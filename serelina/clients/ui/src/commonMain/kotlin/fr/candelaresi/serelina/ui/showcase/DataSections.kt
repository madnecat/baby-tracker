package fr.candelaresi.serelina.ui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.components.ActionRow
import fr.candelaresi.serelina.ui.components.Avatar
import fr.candelaresi.serelina.ui.components.AvatarSize
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.MiniTimerBar
import fr.candelaresi.serelina.ui.components.Owner
import fr.candelaresi.serelina.ui.components.OwnerTag
import fr.candelaresi.serelina.ui.components.PersonPicker
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.SecondTimer
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.ShownPerson
import fr.candelaresi.serelina.ui.components.Stepper
import fr.candelaresi.serelina.ui.components.SummaryCard
import fr.candelaresi.serelina.ui.components.TimerCard
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.components.Wheel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_biberon
import fr.candelaresi.serelina.ui.resources.ic_pill
import fr.candelaresi.serelina.ui.resources.ic_trash_2
import fr.candelaresi.serelina.ui.theme.Space
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

internal val DemoPeople = listOf("Léa", "Maman", "Papa").map { ShownPerson(it) }
internal const val DEMO_NOTE = "Pré-rempli avec le volume du dernier biberon (09:30). Modifiable avant d’enregistrer."

/** Toutes les heures d'une journée, de cinq en cinq minutes. */
private val Times = List(24 * 12) { "${it / 12}".padStart(2, '0') + ":" + "${it % 12 * 5}".padStart(2, '0') }

@Composable
internal fun ValuesSection() = Section("Valeurs sans clavier") {
    var volume by remember { mutableIntStateOf(120) }
    var time by remember { mutableIntStateOf(Times.indexOf("13:50")) }
    Stepper(
        "$volume",
        "ml",
        step = "10",
        label = "Volume",
        onDecrease = { volume -= 10 },
        onIncrease = { volume += 10 },
        canDecrease = volume > 10,
        canIncrease = volume < 300,
    )
    Wheel(Times, time, { time = it }, "Heure", Modifier.width(220.dp).align(Alignment.CenterHorizontally))
}

@Composable
internal fun ListsSection() = Section("Cartes, listes et avatars") {
    var person by remember { mutableIntStateOf(0) }
    SummaryCard("Prochain sommeil", "vers 14 h 20", Modifier.fillMaxWidth(), "estimation", "éveillée depuis 1 h 35")
    ListCard {
        ListRow("Plage de nuit", value = "19:00 → 07:00", divider = true, onClick = {})
        ListRow("Biberon", detail = "il y a 2 h", value = "120 ml", icon = Res.drawable.ic_biberon, divider = true) {}
        ListRow("Supprimer le compte", icon = Res.drawable.ic_trash_2, destructive = true, onClick = {})
    }
    ListCard {
        ActionRow(Res.drawable.ic_pill, "Paracétamol", "possible maintenant · dernière à 2:10", {}, divider = true) { SecondaryButton("Donner", {}, size = ButtonSize.Card) }
        ActionRow(Res.drawable.ic_pill, "Ibuprofène", "donné à 6:30", {}, note = "pas avant 12:30")
    }
    PersonPicker(DemoPeople, person, { person = it })
    Row(horizontalArrangement = Arrangement.spacedBy(Space.m), verticalAlignment = Alignment.CenterVertically) {
        AvatarSize.entries.forEach { Avatar("Léa", size = it) }
    }
    OwnerTag(Owner.Household)
    InfoNote(DEMO_NOTE)
}

@Composable
internal fun TimersSection() = Section("Minuteurs") {
    var seconds by remember { mutableIntStateOf(18 * 60 + 42) }
    var paused by remember { mutableStateOf(false) }
    var side by remember { mutableIntStateOf(0) }
    LaunchedEffect(paused) {
        while (!paused) {
            delay(1_000)
            seconds++
        }
    }
    TimerCard(
        TimerKind.Feeding,
        if (paused) "Tétée en pause" else "Tétée en cours",
        clock(seconds),
        info = "depuis 3 min".takeIf { paused },
        paused = paused,
        choice = {
            SegmentedControl(listOf("Gauche · 12 min", "Droite · 6 min"), side, { side = it }, Modifier.fillMaxWidth(), fill = true)
        },
    ) {
        if (paused) {
            PrimaryButton("Reprendre", { paused = false }, size = ButtonSize.Card)
            SecondaryButton("Arrêter", {}, size = ButtonSize.Card)
        } else {
            SecondaryButton("Pause", { paused = true }, size = ButtonSize.Card)
            PrimaryButton("Arrêter", {}, size = ButtonSize.Card)
        }
    }
    TimerCard(
        TimerKind.Sleep,
        "Sommeil en cours",
        "1:12:30",
        info = "endormie à 13:05",
        second = {
            SecondTimer(TimerKind.Outing, "Sortie", "42:10", { SecondaryButton("Terminer", {}, size = ButtonSize.Card) })
        },
    ) { PrimaryButton("Réveil", {}, size = ButtonSize.Card) }
    MiniTimerBar(TimerKind.Feeding, "Tétée · gauche", clock(seconds), onClick = {}, onStop = {})
}

private fun clock(seconds: Int) = "${seconds / 60}:" + "${seconds % 60}".padStart(2, '0')
