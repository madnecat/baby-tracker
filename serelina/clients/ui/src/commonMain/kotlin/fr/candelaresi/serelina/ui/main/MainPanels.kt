package fr.candelaresi.serelina.ui.main

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.flow.NotSavedSheet
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.entry.RemoveEntrySheet
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.PanelContents
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.birth
import fr.candelaresi.serelina.ui.resources.entry_remove_title
import fr.candelaresi.serelina.ui.resources.people_title
import fr.candelaresi.serelina.ui.today.BirthForm
import org.jetbrains.compose.resources.stringResource

/** Ce qui s'ouvre par-dessus les onglets : les feuilles de saisie ([LogPanels]), la croissance ([GrowthPanels]), la naissance, les personnes. */
internal class MainPanels(private val navigator: Navigator, private val data: MainData, private val actions: MainActions, private val journal: JournalPlace) : PanelContents {
    private val log = LogPanels(navigator, data, actions)
    private val growth = GrowthPanels(navigator, data.trends.growth)

    @Composable
    override fun title(panel: Panel) = when (panel) {
        Panel.Birth -> stringResource(Res.string.birth)
        Panel.People -> stringResource(Res.string.people_title)
        is Panel.RemoveEntry -> stringResource(Res.string.entry_remove_title)
        else -> growth.title(panel) ?: log.title(panel)
    }

    @Composable
    override fun owner(panel: Panel) = if (panel == Panel.Birth || panel == Panel.People) null else log.owner(panel)

    @Composable
    override fun ColumnScope.Content(panel: Panel, close: () -> Unit) = when (panel) {
        Panel.Birth -> Birth(close)
        Panel.People -> Persons(menu = false, close)
        is Panel.RemoveEntry -> RemoveEntrySheet(panel.eventId, data.journal, journal, close)
        is Panel.Measure, is Panel.RemoveMeasure, is Panel.GrowthReference -> growth.Content(panel, close)
        is Panel.NotSaved -> NotSavedSheet(title(panel.form), panel.unsure, onAgain = { navigator.openPanel(panel.form) }, close)
        else -> log.Content(panel, close)
    }

    @Composable
    override fun ColumnScope.PeopleMenu(close: () -> Unit) = Persons(menu = true, close)

    @Composable
    private fun Birth(close: () -> Unit) {
        // Né : la feuille se referme, l'enfant a maintenant ses vraies cartes.
        if (!data.person.isExpected) return LaunchedEffect(Unit) { close() }
        BirthForm(data.person.displayName.orEmpty(), data.person.childSex, data.clock.today(), data.birth, actions.onBirth)
    }

    @Composable
    private fun Persons(menu: Boolean, close: () -> Unit) = PeopleList(
        data,
        menu,
        onPerson = {
            actions.onPerson(it)
            close()
        },
        onSettings = {
            navigator.open(Screen.Settings)
            close()
        },
    )
}
