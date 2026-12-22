package fr.candelaresi.serelina.ui.showcase

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.ChoiceTile
import fr.candelaresi.serelina.ui.components.EntryTile
import fr.candelaresi.serelina.ui.components.InfoNote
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

/** Le seul choix sans consistance. */
private const val PEE = "Pipi"

private val When = listOf("Maintenant", "−10 min", "−30 min", "Autre…")

@Composable
internal fun SheetsSection() = Section("Feuilles") {
    var open by remember { mutableStateOf<DemoSheet?>(null) }
    val close = { open = null }
    Card {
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
private fun EntrySheet(onDismiss: () -> Unit) = Sheet("Noter", onDismiss) { close ->
    var person by remember { mutableIntStateOf(0) }
    PersonPicker(DemoPeople, person, { person = it })
    val tiles = listOf(
        Triple(Res.drawable.ic_tetee, "Tétée", "gauche suggéré"),
        Triple(Res.drawable.ic_biberon, "Biberon", "120 ml, comme le dernier"),
        Triple(Res.drawable.ic_couche, "Couche", null),
        Triple(Res.drawable.ic_moon, "Sommeil", "éveillée depuis 1 h 35"),
        Triple(Res.drawable.ic_pill, "Médicament", "vit. D à donner"),
        Triple(Res.drawable.ic_thermometer, "Température", null),
        Triple(Res.drawable.ic_sortie, "Sortie", null),
        Triple(Res.drawable.ic_snowflake, "Congeler une poche", "lait au congélateur"),
        Triple(Res.drawable.ic_tummy_time, "Tummy time", null),
        Triple(Res.drawable.ic_ellipsis, "Plus…", null),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { pair ->
            // Les deux tuiles d'une ligne prennent la hauteur de la plus grande.
            Row(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(10.dp)) {
                pair.forEach { (icon, title, detail) ->
                    EntryTile(icon, title, close, Modifier.weight(1f).fillMaxHeight(), detail)
                }
            }
        }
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
private fun BottleSheet(onDismiss: () -> Unit) = Sheet("Biberon", onDismiss, person = "Léa") { close ->
    var volume by remember { mutableIntStateOf(120) }
    var content by remember { mutableIntStateOf(1) }
    var time by remember { mutableIntStateOf(0) }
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
    var selected by remember { mutableIntStateOf(Temperatures.indexOf("38,1")) }
    GroupLabel("Mesure")
    Wheel(Temperatures, selected, { selected = it }, "Mesure", unit = "°C", large = true)
    InfoNote("La roue part de la dernière mesure (38,4 °C, il y a 3 h). Elle avance de 0,1 °C.")
    PrimaryButton("Enregistrer", close, Modifier.fillMaxWidth())
}
