package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.child.CONTRACTIONS
import fr.candelaresi.serelina.ui.child.childSex
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.household.HouseholdScreen
import fr.candelaresi.serelina.ui.household.HouseholdView
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalScreen
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.nochild.NoChildJournal
import fr.candelaresi.serelina.ui.nochild.NoChildToday
import fr.candelaresi.serelina.ui.nochild.NoChildTrends
import fr.candelaresi.serelina.ui.today.TodayDoors
import fr.candelaresi.serelina.ui.today.TodayPerson
import fr.candelaresi.serelina.ui.today.TodayScreen
import fr.candelaresi.serelina.ui.today.TodayState
import fr.candelaresi.serelina.ui.trends.TrendKind
import fr.candelaresi.serelina.ui.trends.TrendsScreen

/** Le premier écran de chaque onglet. [today] : la réponse à montrer, de jour ou de nuit. */
@Composable
internal fun RootScreen(
    tab: Tab,
    navigator: Navigator,
    data: MainData,
    today: TodayState,
    actions: MainActions,
    journal: JournalPlace,
    places: TabPlaces,
    night: Boolean,
    banner: @Composable () -> Unit,
) {
    if (data.people.children.isEmpty() && tab != Tab.Household) return NoChildTab(tab, data, actions)
    when (tab) {
        Tab.Today -> TodayScreen(todayPerson(data), today, actions.today, todayDoors(navigator, data, places), night && data.person.isBorn, banner)
        Tab.Journal -> JournalScreen(navigator, data.journal, data.contractions, journal) { places.journal = it }
        Tab.Trends -> TrendsScreen(navigator, data.trends, places.period) { places.period = it }
        Tab.Household -> HouseholdScreen(navigator, data.people, data.household, data.freezer, places.household, { places.household = it }, actions.noChild.onAddChild)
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
    TodayPerson(shownPerson(this), adult = !isChild, childSex, data.people.caregiver, severalChildren = data.people.children.size > 1, contractions = data.contractions.takeIf { !isChild && CONTRACTIONS in features })
}

/** Un aidant n'a que cet écran : ses cartes ne mènent nulle part, sauf au congélateur. */
private fun todayDoors(navigator: Navigator, data: MainData, places: TabPlaces): TodayDoors {
    val editable = data.hasTabs && data.person.isBorn
    return TodayDoors(
        onLog = { navigator.openPanel(Panel.Log()) },
        onBottle = { navigator.openPanel(Panel.Entry(EventKind.Bottle, data.person.id)) },
        onMedications = { navigator.openPanel(Panel.Medications(data.person.id)) },
        onBirth = if (data.hasTabs) ({ navigator.openPanel(Panel.Birth) }) else null,
        // Le jour d'aujourd'hui, à son premier écran. La carte de la nuit n'y montre que le sommeil.
        onJournal = if (data.hasTabs) ({ filter ->
            places.journal = JournalPlace(filter = filter, series = false)
            navigator.show(Tab.Journal)
        }) else null,
        // « Courbe » : la température, qu'elle soit ou non parmi les graphiques choisis.
        onCurve = if (data.hasTabs) ({
            navigator.show(Tab.Trends)
            navigator.open(Screen.TrendChart(TrendKind.Temperature))
        }) else null,
        onFreezer = {
            if (data.hasTabs) {
                places.household = HouseholdView.Freezer
                navigator.show(Tab.Household)
            } else navigator.open(Screen.Freezer)
        },
        onContractions = { navigator.open(Screen.Contractions(data.person.id)) },
        onEditCards = if (editable) ({ navigator.open(Screen.EditCards) }) else null,
    )
}
