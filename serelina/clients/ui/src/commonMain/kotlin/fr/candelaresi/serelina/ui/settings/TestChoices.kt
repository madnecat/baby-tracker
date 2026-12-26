package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import fr.candelaresi.serelina.ui.components.GroupName
import fr.candelaresi.serelina.ui.components.SegmentedControl
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.theme.Space
import kotlinx.coroutines.selects.select

/** Un réglage pour essayer l'app. [resetsTabs] : il retire peut-être l'onglet affiché. Ses textes ne se traduisent pas. */
internal class TestChoice(val label: String, val options: List<String>, val selected: Int, val resetsTabs: Boolean = false, val onSelect: (Int) -> Unit)

/** Tout en bas des Réglages, dans une version de test : de quoi essayer un cas sans l'attendre. */
@Composable
internal fun TestChoices(place: SettingsPlace) {
    val navigator = place.navigator
    place.settings.tests.forEach { choice ->
        GroupName(choice.label, Modifier.padding(start = Space.xs))
        SegmentedControl(
            choice.options,
            choice.selected,
            {
                // Un aidant n'a qu'Aujourd'hui : on y revient avant de lui retirer les onglets.
                if (choice.resetsTabs && navigator.tab != Tab.Today) {
                    navigator.select(Tab.Today)
                    navigator.openSettings()
                }
                choice.onSelect(it)
            },
            Modifier.fillMaxWidth(),
            fill = true,
        )
    }
}
