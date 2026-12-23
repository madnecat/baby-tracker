package fr.candelaresi.serelina.ui.provisional

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import fr.candelaresi.serelina.ui.components.AlertButton
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.components.ListCard
import fr.candelaresi.serelina.ui.components.ListRow
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.components.SummaryCard
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.ListDetail
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.showcase.GroupLabel
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.ThemeMode
import org.jetbrains.compose.resources.stringResource

/** Une saisie d'exemple : son nom, sa précision, son heure. */
private val Entries = listOf(
    Triple("Tétée", "27 min · gauche puis droite", "14:02"),
    Triple("Couche", "pipi", "12:40"),
    Triple("Sommeil", "1 h 05", "11:10"),
    Triple("Biberon", "120 ml", "09:30"),
    Triple("Vitamine D", "1 goutte", "08:15"),
    Triple("Tétée", "18 min · droite", "07:40"),
    Triple("Sommeil", "6 h 20", "01:15"),
    Triple("Couche", "les deux", "00:55"),
    Triple("Tétée", "22 min · gauche", "00:30"),
    Triple("Sommeil", "3 h 10", "21:05"),
    Triple("Biberon", "90 ml", "20:45"),
    Triple("Couche", "pipi", "20:30"),
)

private val Members = listOf("Thomas" to "Parent · vous", "Maman" to "Parent", "Nounou" to "Aidant")

@Composable
internal fun JournalScreen(navigator: Navigator) =
    AppScreen(stringResource(Tab.Journal.label), overline = "Mardi 2 décembre") {
        ListDetail(placeholder = { Hint("Choisir une saisie pour voir son détail.") }) {
            ScrollingColumn {
                ListCard {
                    Entries.forEachIndexed { index, (name, detail, time) ->
                        ListRow(
                            name,
                            detail = detail,
                            value = time,
                            divider = index < Entries.lastIndex,
                            selected = navigator.current == Screen.JournalEntry(index),
                            onClick = { navigator.open(Screen.JournalEntry(index)) },
                        )
                    }
                }
            }
        }
    }

@Composable
internal fun JournalEntryScreen(index: Int, onBack: () -> Unit) {
    val (name, detail, time) = Entries[index]
    var quality by rememberSaveable { mutableIntStateOf(0) }
    AppScreen(name, back = BackLink(stringResource(Tab.Journal.label), onBack)) {
        ScrollingColumn {
            SummaryCard("$name · $time", detail, detail = "notée par Thomas")
            GroupLabel("Qualité")
            SegmentedControl(listOf("Efficace", "Rassasiée"), quality, { quality = it }, Modifier.fillMaxWidth(), fill = true)
            SecondaryButton("Supprimer", onBack, Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun TrendsScreen() = AppScreen(stringResource(Tab.Trends.label), overline = "7 derniers jours") {
    ScrollingColumn {
        repeat(5) { SummaryCard("Graphique d’exemple ${it + 1}", "13 h 20", detail = "Le vrai : C-208 (Tendances)") }
    }
}

@Composable
internal fun HouseholdScreen(navigator: Navigator) =
    AppScreen(stringResource(Tab.Household.label), overline = "Le foyer de Léa") {
        ListDetail(placeholder = { Hint("Choisir une personne pour voir sa fiche.") }) {
            ScrollingColumn {
                GroupLabel("Membres")
                ListCard {
                    Members.forEachIndexed { index, (name, role) ->
                        ListRow(
                            name,
                            detail = role,
                            divider = index < Members.lastIndex,
                            selected = navigator.current == Screen.Member(index),
                            onClick = { navigator.open(Screen.Member(index)) },
                        )
                    }
                }
            }
        }
    }

@Composable
internal fun MemberScreen(index: Int, onBack: () -> Unit) {
    val (name, role) = Members[index]
    AppScreen(name, back = BackLink(stringResource(Tab.Household.label), onBack)) {
        ScrollingColumn {
            SummaryCard("a rejoint le 12 sept.", name, detail = role)
            AlertButton("Retirer du foyer", onBack, Modifier.fillMaxWidth())
        }
    }
}

/** Un réglage de la page de démonstration. [resetsTabs] : il retire peut-être l'onglet affiché. */
internal class DemoChoice(val label: String, val options: List<String>, val selected: Int, val resetsTabs: Boolean = false, val onSelect: (Int) -> Unit)

/** [choices] : de quoi essayer chaque cas, sur la page de démonstration seulement. [onQuit] : se déconnecter, ou la quitter. */
internal class ProvisionalSettings(
    val mode: ThemeMode,
    val onMode: (ThemeMode) -> Unit,
    val onQuit: () -> Unit,
    val choices: List<DemoChoice> = emptyList(),
)

/** Les Réglages, en attendant C-210 : l'apparence, et sortir. */
@Composable
internal fun SettingsScreen(settings: ProvisionalSettings, navigator: Navigator) =
    AppScreen("Réglages", back = BackLink(stringResource(navigator.tab.label)) { navigator.back(Screen.Settings) }) {
        ScrollingColumn {
            Choice("Apparence", listOf("Clair", "Sombre", "Nuit"), settings.mode.ordinal) {
                settings.onMode(ThemeMode.entries[it])
            }
            settings.choices.forEach { choice ->
                Choice(choice.label, choice.options, choice.selected) {
                    // Un aidant n'a qu'Aujourd'hui : on y revient avant de lui retirer les onglets.
                    if (choice.resetsTabs && navigator.tab != Tab.Today) {
                        navigator.select(Tab.Today)
                        navigator.open(Screen.Settings)
                    }
                    choice.onSelect(it)
                }
            }
            SecondaryButton("Se déconnecter, ou quitter la démonstration", settings.onQuit, Modifier.fillMaxWidth())
        }
    }

@Composable
private fun Choice(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    GroupLabel(label)
    SegmentedControl(options, selected, onSelect, Modifier.fillMaxWidth(), fill = true)
}

@Composable
private fun Hint(text: String) = Card(Modifier.fillMaxWidth()) {
    Text(text, color = Serelina.colors.text2, style = Serelina.type.body)
}
