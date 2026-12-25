package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalScreen
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.nochild.NoChildJournal
import fr.candelaresi.serelina.ui.nochild.NoChildToday
import fr.candelaresi.serelina.ui.nochild.NoChildTrends
import fr.candelaresi.serelina.ui.provisional.HouseholdScreen
import fr.candelaresi.serelina.ui.provisional.TrendsScreen
import fr.candelaresi.serelina.ui.provisional.asAtNight
import fr.candelaresi.serelina.ui.today.TodayDoors
import fr.candelaresi.serelina.ui.today.TodayPerson
import fr.candelaresi.serelina.ui.today.TodayScreen
import fr.candelaresi.serelina.ui.today.TodayState

/** Le premier écran de chaque onglet. [dayToday] : la réponse à montrer de jour. */
@Composable
internal fun RootScreen(tab: Tab, navigator: Navigator, data: MainData, actions: MainActions, journal: JournalPlace, night: Boolean, dayToday: TodayState, onJournal: (JournalPlace) -> Unit, banner: @Composable () -> Unit) {
    if (data.people.children.isEmpty() && tab != Tab.Household) return NoChildTab(tab, data, actions)
    when (tab) {
        Tab.Today -> {
            val child = data.person.isChild && !data.person.isExpected
            val today = if (night && child) data.today.asAtNight(data.clock) else dayToday
            TodayScreen(todayPerson(data), today, actions.today, todayDoors(navigator, data, onJournal), night && child, banner)
        }
        Tab.Journal -> JournalScreen(navigator, data.journal, journal, onJournal)
        Tab.Trends -> TrendsScreen()
        Tab.Household -> HouseholdScreen(navigator)
    }
}

@Composable
private fun NoChildTab(tab: Tab, data: MainData, actions: MainActions) = when (tab) {
    Tab.Today -> NoChildToday(data.clock.today(), actions.noChild)
    Tab.Journal -> NoChildJournal(actions.noChild)
    Tab.Trends -> NoChildTrends(actions.noChild)
    Tab.Household -> Unit
}

@Composable
private fun todayPerson(data: MainData) = with(data.person) {
    TodayPerson(shownPerson(this), adult = !isChild, childSex, data.people.caregiver, severalChildren = data.people.children.size > 1)
}

/** Un aidant n'a que cet écran : ses cartes ne mènent nulle part. Les poches viennent avec C-209 (Foyer et congélateur). */
private fun todayDoors(navigator: Navigator, data: MainData, onJournal: (JournalPlace) -> Unit): TodayDoors {
    fun to(tab: Tab) = if (data.hasTabs) ({ navigator.select(tab) }) else null
    val editable = data.hasTabs && data.person.isChild && !data.person.isExpected
    return TodayDoors(
        onLog = { navigator.openPanel(Panel.Log()) },
        onBottle = { navigator.openPanel(Panel.Entry(EventKind.Bottle, data.person.id)) },
        onMedications = { navigator.openPanel(Panel.Medications(data.person.id)) },
        onBirth = if (data.hasTabs) ({ navigator.openPanel(Panel.Birth) }) else null,
        // Le jour d'aujourd'hui, à son premier écran. La carte de la nuit n'y montre que le sommeil.
        onJournal = if (data.hasTabs) ({ filter ->
            onJournal(JournalPlace(filter = filter))
            navigator.show(Tab.Journal)
        }) else null,
        onTrends = to(Tab.Trends),
        onFreezer = to(Tab.Household),
        onEditCards = if (editable) ({ navigator.open(Screen.EditCards) }) else null,
    )
}
