package fr.candelaresi.serelina.ui.main

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.components.Owner
import fr.candelaresi.serelina.ui.flow.NotSavedSheet
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.entry.RemoveEntrySheet
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.PanelContents
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.birth
import fr.candelaresi.serelina.ui.resources.entry_remove_title
import fr.candelaresi.serelina.ui.resources.not_saved_again
import fr.candelaresi.serelina.ui.resources.not_saved_refused
import fr.candelaresi.serelina.ui.resources.not_saved_unsure
import fr.candelaresi.serelina.ui.resources.people_title
import fr.candelaresi.serelina.ui.today.BirthForm
import org.jetbrains.compose.resources.stringResource

/**
 * Ce qui s'ouvre par-dessus les onglets : les feuilles de saisie ([LogPanels]), la croissance ([GrowthPanels]), le Foyer
 * ([HouseholdPanels]), le congélateur ([FreezerPanels]), les Réglages ([SettingsPanels]), la naissance, les personnes.
 */
internal class MainPanels(private val navigator: Navigator, private val data: MainData, private val actions: MainActions, private val journal: JournalPlace) : PanelContents {
    private val log = LogPanels(navigator, data, actions)
    private val growth = GrowthPanels(navigator, data.growth)
    private val household = HouseholdPanels(navigator, data)
    private val freezer = FreezerPanels(navigator, data)
    private val settings = SettingsPanels(navigator, data, actions)

    @Composable
    override fun title(panel: Panel) = when (panel) {
        Panel.Birth -> stringResource(Res.string.birth)
        Panel.People -> stringResource(Res.string.people_title)
        is Panel.RemoveEntry -> stringResource(Res.string.entry_remove_title)
        else -> growth.title(panel) ?: household.title(panel) ?: freezer.title(panel) ?: settings.title(panel) ?: log.title(panel)
    }

    @Composable
    override fun owner(panel: Panel): Owner? = when (panel) {
        // Leur titre dit déjà de qui il s'agit.
        Panel.Birth, Panel.People, is Panel.RemoveChild, is Panel.RemoveMember -> null
        Panel.TimeZone, is Panel.Export, Panel.HealthConsent, is Panel.SettingNotSaved -> null
        is Panel.ChildName -> childOwner(panel.childId)
        is Panel.ChildDate -> childOwner(panel.childId)
        Panel.Thaw, is Panel.Thawed, is Panel.Bag, is Panel.DiscardBag -> Owner.Household
        is Panel.NotSaved -> owner(panel.form)
        else -> log.owner(panel)
    }

    @Composable
    private fun childOwner(childId: String) = data.people.children.find { it.id == childId }?.let { Owner.Person(shownPerson(it)) }

    @Composable
    override fun ColumnScope.Content(panel: Panel, close: () -> Unit) = when (panel) {
        Panel.Birth -> Birth(close)
        Panel.People -> Persons(menu = false, close)
        is Panel.RemoveEntry -> RemoveEntrySheet(panel.eventId, data.journal, journal, close)
        is Panel.Measure, is Panel.RemoveMeasure, is Panel.GrowthReference -> growth.Content(panel, close)
        is Panel.ChildName, is Panel.ChildDate, is Panel.RemoveChild, is Panel.RemoveMember -> household.Content(panel, close)
        Panel.Thaw, is Panel.Thawed, is Panel.Bag, is Panel.DiscardBag -> freezer.Content(panel, close)
        Panel.TimeZone, is Panel.Export, Panel.HealthConsent, is Panel.SettingNotSaved -> with(settings) { Content(panel, close) }
        is Panel.NotSaved -> NotSavedSheet(
            stringResource(if (panel.unsure) Res.string.not_saved_unsure else Res.string.not_saved_refused, title(panel.form)),
            again = stringResource(Res.string.not_saved_again),
            onAgain = { navigator.openPanel(panel.form) },
            close,
        )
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
            navigator.openSettings()
            close()
        },
    )
}
