package fr.candelaresi.serelina.ui.provisional

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import fr.candelaresi.serelina.ui.components.SecondaryButton
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.navigation.AppScreen
import fr.candelaresi.serelina.ui.navigation.BackLink
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.ScrollingColumn
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.showcase.GroupLabel
import fr.candelaresi.serelina.ui.theme.ThemeMode
import org.jetbrains.compose.resources.stringResource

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
