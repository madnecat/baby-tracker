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
import fr.candelaresi.serelina.ui.navigation.RunningTimer
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.showcase.GroupLabel
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.ThemeMode
import io.ktor.client.call.body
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
internal fun TodayScreen(person: String, caregiver: Boolean, timers: List<RunningTimer>) = AppScreen(
    title = if (caregiver) person else stringResource(Tab.Today.label),
    overline = if (caregiver) "Mode aidant · Nounou" else "Mardi 2 décembre · 14 h 05",
) {
    ScrollingColumn {
        timers.forEach { SummaryCard("${it.title} (minuteur d’exemple)", it.time) }
        SummaryCard("Prochain sommeil", "vers 14 h 20", note = "estimation", detail = "éveillée depuis 1 h 35")
        repeat(6) { SummaryCard("Carte d’exemple ${it + 1}", "Écran provisoire", detail = "Le vrai : C-205 (Aujourd’hui)") }
    }
}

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

/** Les Réglages provisoires servent à essayer la navigation : thème, rôle, minuteurs. */
@Composable
internal fun SettingsScreen(settings: DemoSettings, navigator: Navigator) =
    AppScreen("Réglages", back = BackLink(stringResource(navigator.tab.label)) { navigator.back(Screen.Settings) }) {
        ScrollingColumn {
            Choice("Apparence", listOf("Clair", "Sombre", "Nuit"), settings.mode.ordinal) {
                settings.onMode(ThemeMode.entries[it])
            }
            Choice("Rôle", listOf("Parent", "Aidant"), if (settings.caregiver) 1 else 0) {
                // Un aidant n'a qu'Aujourd'hui : on y revient avant de lui retirer les onglets.
                if (navigator.tab != Tab.Today) {
                    navigator.select(Tab.Today)
                    navigator.open(Screen.Settings)
                }
                settings.onCaregiver(it == 1)
            }
            Choice("Minuteurs en cours", listOf("Aucun", "Un", "Deux"), settings.timerCount, settings.onTimerCount)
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
