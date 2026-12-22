package fr.candelaresi.serelina.ui.showcase

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.ChoiceTile
import fr.candelaresi.serelina.ui.components.EntryTile
import fr.candelaresi.serelina.ui.components.EntryTileGrid
import fr.candelaresi.serelina.ui.components.InfoNote
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.PersonPicker
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.components.Sheet
import fr.candelaresi.serelina.ui.components.SingleChoiceChips
import fr.candelaresi.serelina.ui.components.Stepper
import fr.candelaresi.serelina.ui.components.Wheel
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_biberon
import fr.candelaresi.serelina.ui.resources.ic_couche
import fr.candelaresi.serelina.ui.resources.ic_ellipsis
import fr.candelaresi.serelina.ui.resources.ic_moon
import fr.candelaresi.serelina.ui.resources.ic_pill
import fr.candelaresi.serelina.ui.resources.ic_snowflake
import fr.candelaresi.serelina.ui.resources.ic_sortie
import fr.candelaresi.serelina.ui.resources.ic_tetee
import fr.candelaresi.serelina.ui.resources.ic_thermometer
import fr.candelaresi.serelina.ui.resources.ic_tummy_time
import fr.candelaresi.serelina.ui.theme.Space

private enum class DemoSheet(val row: String) {
    Entry("Noter (H2.1)"),
    Diaper("Couche (H2.7)"),
    Bottle("Biberon (H2.8)"),
    Temperature("Température (Ref-Feuilles)"),
}

internal const val BOTTLE = "Biberon"

/** Le seul choix sans consistance. */
private const val PEE = "Pipi"

private val When = listOf("Maintenant", "−10 min", "−30 min", "Autre…")

@Composable
internal fun SheetsSection() = Section("Feuilles") {
    var open by remember { mutableStateOf<DemoSheet?>(null) }
    val close = { open = null }
    ListCard {
        DemoSheet.entries.forEachIndexed { index, sheet ->
            ListRow(sheet.row, divider = index < DemoSheet.entries.lastIndex, onClick = { open = sheet })
        }
    }
    when (open) {
        null -> Unit
        DemoSheet.Entry -> EntrySheet(close)
        DemoSheet.Diaper -> DiaperSheet(close)
        DemoSheet.Bottle -> BottleSheet(close)
        DemoSheet.Temperature -> TemperatureSheet(close)
    }
}

@Composable
private fun EntrySheet(onDismiss: () -> Unit) = Sheet("Noter", onDismiss) { close -> EntryTiles { close() } }

/** Le contenu de « Noter », aussi montré par les écrans provisoires. [onTile] reçoit le nom de la tuile touchée. */
@Composable
internal fun EntryTiles(people: List<String> = DemoPeople, onTile: (String) -> Unit) {
    var person by rememberSaveable { mutableIntStateOf(0) }
    PersonPicker(people, person, { person = it })
    val tiles = listOf(
        Triple(Res.drawable.ic_tetee, "Tétée", "gauche suggéré"),
        Triple(Res.drawable.ic_biberon, BOTTLE, "120 ml, comme le dernier"),
        Triple(Res.drawable.ic_couche, "Couche", null),
        Triple(Res.drawable.ic_moon, "Sommeil", "éveillée depuis 1\u00A0h\u00A035"),
        Triple(Res.drawable.ic_pill, "Médicament", "vit. D à donner"),
        Triple(Res.drawable.ic_thermometer, "Température", null),
        Triple(Res.drawable.ic_sortie, "Sortie", null),
        Triple(Res.drawable.ic_snowflake, "Congeler une poche", "lait au congélateur"),
        Triple(Res.drawable.ic_tummy_time, "Tummy time", null),
        Triple(Res.drawable.ic_ellipsis, "Plus…", null),
    )
    EntryTileGrid {
        tiles.forEach { (icon, title, detail) -> EntryTile(icon, title, { onTile(title) }, detail = detail) }
    }
}

@Composable
private fun DiaperSheet(onDismiss: () -> Unit) = Sheet("Couche", onDismiss, person = "Léa") { close ->
    var kind by remember { mutableStateOf<String?>(null) }
    var texture by remember { mutableStateOf<Int?>(null) }
    var time by remember { mutableIntStateOf(0) }
    Row(Modifier.selectableGroup(), Arrangement.spacedBy(10.dp)) {
        listOf(PEE, "Selles", "Les deux").forEach {
            ChoiceTile(it, it == kind, { kind = it }, Modifier.weight(1f))
        }
    }
    AnimatedVisibility(kind != null && kind != PEE) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.l)) {
            GroupLabel("Consistance (facultatif)")
            SingleChoiceChips(
                listOf("Liquide", "Molle", "Normale", "Dure"),
                texture,
                { texture = if (texture == it) null else it },
            )
        }
    }
    GroupLabel("Quand")
    SingleChoiceChips(When, time, { time = it })
    PrimaryButton("Enregistrer", close, Modifier.fillMaxWidth(), enabled = kind != null)
}

@Composable
private fun BottleSheet(onDismiss: () -> Unit) = Sheet(BOTTLE, onDismiss, person = "Léa") { close -> BottleForm(close) }

/** Le contenu de la feuille Biberon, aussi montré par les écrans provisoires. */
@Composable
internal fun BottleForm(close: () -> Unit) {
    var volume by rememberSaveable { mutableIntStateOf(120) }
    var content by rememberSaveable { mutableIntStateOf(1) }
    var time by rememberSaveable { mutableIntStateOf(0) }
    GroupLabel("Volume")
    Stepper("$volume", "ml", "10", "Volume", { volume -= 10 }, { volume += 10 }, canDecrease = volume > 10)
    InfoNote(DEMO_NOTE)
    GroupLabel("Contenu")
    SingleChoiceChips(listOf("Lait maternel", "Lait infantile", "Mixte"), content, { content = it })
    GroupLabel("Quand")
    SingleChoiceChips(When, time, { time = it })
    PrimaryButton("Enregistrer", close, Modifier.fillMaxWidth())
}

/** De 34,0 à 42,0, de dixième en dixième. */
private val Temperatures = (340..420).map { "${it / 10},${it % 10}" }

@Composable
private fun TemperatureSheet(onDismiss: () -> Unit) = Sheet("Température", onDismiss, person = "Léa") { close ->
    var selected by remember { mutableIntStateOf(Temperatures.indexOf("38,4")) }
    GroupLabel("Mesure")
    Wheel(Temperatures, selected, { selected = it }, "Mesure", unit = "°C", large = true)
    InfoNote("La roue part de la dernière mesure (38,4 °C, il y a 3 h). Elle avance de 0,1 °C.")
    PrimaryButton("Enregistrer", close, Modifier.fillMaxWidth())
}
