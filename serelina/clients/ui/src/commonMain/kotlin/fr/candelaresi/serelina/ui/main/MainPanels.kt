package fr.candelaresi.serelina.ui.main

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.PanelContents
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_log
import fr.candelaresi.serelina.ui.resources.birth
import fr.candelaresi.serelina.ui.resources.event_bottle
import fr.candelaresi.serelina.ui.resources.people_title
import fr.candelaresi.serelina.ui.showcase.BOTTLE
import fr.candelaresi.serelina.ui.showcase.BottleForm
import fr.candelaresi.serelina.ui.showcase.EntryTiles
import fr.candelaresi.serelina.ui.today.BirthForm
import org.jetbrains.compose.resources.stringResource

/** Ce qui s'ouvre par-dessus les onglets. « Noter » et « Biberon » sont provisoires : C-206 (Saisie). */
internal class MainPanels(private val navigator: Navigator, private val data: MainData, private val actions: MainActions) : PanelContents {
    @Composable
    override fun title(panel: Panel) = when (panel) {
        Panel.Log -> stringResource(Res.string.action_log)
        Panel.Bottle -> stringResource(Res.string.event_bottle)
        Panel.Birth -> stringResource(Res.string.birth)
        Panel.People -> stringResource(Res.string.people_title)
    }

    override fun person(panel: Panel) = data.person.displayName.takeIf { panel == Panel.Bottle }

    @Composable
    override fun ColumnScope.Content(panel: Panel, close: () -> Unit) = when (panel) {
        Panel.Log -> {
            val names = data.people.all.map { nameOf(it) }
            EntryTiles(names) { if (it == BOTTLE) navigator.openPanel(Panel.Bottle) else close() }
        }
        Panel.Bottle -> BottleForm(close)
        Panel.Birth -> Birth(close)
        Panel.People -> Persons(menu = false, close)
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
