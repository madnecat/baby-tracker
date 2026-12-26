package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.contraction.ContractionsScreen
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.inTimerOrder
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.shortTimerTitle
import fr.candelaresi.serelina.ui.freezer.stock.FreezerScreen
import fr.candelaresi.serelina.ui.growth.GrowthScreen
import fr.candelaresi.serelina.ui.household.ChildProfileScreen
import fr.candelaresi.serelina.ui.household.FeaturesListScreen
import fr.candelaresi.serelina.ui.household.InviteMemberScreen
import fr.candelaresi.serelina.ui.household.MemberScreen
import fr.candelaresi.serelina.ui.journal.entry.EntryScreen
import fr.candelaresi.serelina.ui.journal.slot.AddScreen
import fr.candelaresi.serelina.ui.navigation.MainShell
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.RunningTimer
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.rememberNavigator
import fr.candelaresi.serelina.ui.opening.Opening
import fr.candelaresi.serelina.ui.opening.UpdatingNote
import fr.candelaresi.serelina.ui.opening.rememberNightPassage
import fr.candelaresi.serelina.ui.settings.SettingContent
import fr.candelaresi.serelina.ui.settings.SettingsPlace
import fr.candelaresi.serelina.ui.settings.SettingsScreen
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.today.EditCardsScreen
import fr.candelaresi.serelina.ui.today.TodayActions
import fr.candelaresi.serelina.ui.today.isBusy
import fr.candelaresi.serelina.ui.trends.customize.CustomizeScreen
import fr.candelaresi.serelina.ui.trends.detail.TrendChartScreen
import fr.candelaresi.serelina.ui.units.LocalUnits

/**
 * Les onglets, une fois connecté : quel écran pour chaque destination. Sans appel : la page de démonstration l'affiche
 * avec ses exemples, comme [ConnectedMain] avec le serveur.
 *
 * [onNight] : les barres du système suivent le thème Nuit. [opening] : la fleur de l'ouverture, qui peut cacher tout ça.
 * [banner] : l'annonce en cours, en tête d'Aujourd'hui.
 */
@Composable
internal fun MainScreen(
    data: MainData,
    actions: MainActions,
    mode: ThemeMode,
    onNight: (Boolean) -> Unit,
    navigator: Navigator = rememberNavigator(),
    opening: Opening = remember { Opening(starting = false) },
    banner: @Composable () -> Unit = {},
) {
    val passage = rememberNightPassage(data.person.id, data.night, wait = navigator.panel != null, opening.covered)
    val night = passage.night
    LaunchedEffect(night) { onNight(night) }
    AutomaticPanels(navigator, data, actions)
    CompositionLocalProvider(LocalHouseholdClock provides data.clock, LocalUnits provides data.units) {
        MainTheme(passage, mode) {
            val places = rememberTabPlaces(data.person.id)
            val journal = places.journal.within(data.journal.groups)
            val timers = data.today.today?.timers.orEmpty()
            val today = rememberShownToday(data, night)
            val settings = SettingsPlace(navigator, data.people, data.person, data.household, data.settings, actions.device)
            MainShell(
                navigator,
                shownPerson(data.person),
                MainPanels(navigator, data, actions, journal),
                tabs = data.hasTabs,
                timers = timers.inTimerOrder().map { reminderOf(it, actions.today) },
                onStopTimer = { stopped -> timers.find { it.id == stopped.id }?.let { actions.today.timer(it, TimerAction.Stop) } },
                night = night,
                note = { UpdatingNote(opening.updating, it) },
            ) { screen ->
                when (screen) {
                    is Screen.Root -> RootScreen(screen.tab, navigator, data, today, actions, journal, places, night, banner)
                    Screen.EditCards -> EditCardsScreen(data.cards, data.cardsProblem, actions.onCards, actions.onRetryCards) { navigator.back(screen) }
                    is Screen.JournalEntry -> EntryScreen(screen.eventId, navigator, data.journal, journal)
                    is Screen.JournalAdd -> AddScreen(screen, navigator, data.journal, journal)
                    is Screen.Contractions -> ContractionsScreen(screen, navigator, data.person.id, data.contractions)
                    is Screen.TrendChart -> TrendChartScreen(screen, navigator, data.trends, places.period) { places.period = it }
                    Screen.CustomizeTrends -> CustomizeScreen(data.trends, places.period) { navigator.back(screen) }
                    Screen.Growth -> GrowthScreen(navigator, data.trends.growth)
                    is Screen.Child -> ChildProfileScreen(screen.personId, navigator, data.people, data.household) {
                        // « La naissance » porte sur la personne affichée.
                        actions.onPerson(it)
                        navigator.openPanel(Panel.Birth)
                    }
                    is Screen.Member -> MemberScreen(screen.accountId, navigator, data.people, data.household)
                    is Screen.Features -> FeaturesListScreen(screen.personId, navigator, data.people, data.household.features)
                    Screen.Invite -> InviteMemberScreen(navigator, data.household.inviting(), data.household, actions.device, data.people.myName)
                    Screen.Freezer -> FreezerScreen(navigator, data.freezer)
                    Screen.Settings -> SettingsScreen(settings)
                    is Screen.Setting -> SettingContent(screen.kind, settings)
                }
            }
        }
    }
}

/** Le rappel d'un minuteur, hors d'Aujourd'hui. */
@Composable
private fun reminderOf(event: EventResponse, actions: TodayActions) =
    RunningTimer(event.id, event.kind?.timer ?: TimerKind.Other, shortTimerTitle(event), event.chrono, stopping = actions.isBusy(event, TimerAction.Stop))
