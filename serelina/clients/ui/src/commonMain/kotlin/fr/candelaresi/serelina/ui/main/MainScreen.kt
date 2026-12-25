package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.inTimerOrder
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.shortTimerTitle
import fr.candelaresi.serelina.ui.growth.GrowthScreen
import fr.candelaresi.serelina.ui.hasTabs
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.entry.EntryScreen
import fr.candelaresi.serelina.ui.journal.slot.AddScreen
import fr.candelaresi.serelina.ui.navigation.MainShell
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.RunningTimer
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.rememberNavigator
import fr.candelaresi.serelina.ui.opening.Opening
import fr.candelaresi.serelina.ui.opening.UpdatingNote
import fr.candelaresi.serelina.ui.opening.rememberNightPassage
import fr.candelaresi.serelina.ui.provisional.MemberScreen
import fr.candelaresi.serelina.ui.provisional.ProvisionalSettings
import fr.candelaresi.serelina.ui.provisional.SettingsScreen
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.today.EditCardsScreen
import fr.candelaresi.serelina.ui.today.TodayActions
import fr.candelaresi.serelina.ui.today.isBusy
import fr.candelaresi.serelina.ui.trends.TrendPeriod
import fr.candelaresi.serelina.ui.trends.customize.CustomizeScreen
import fr.candelaresi.serelina.ui.trends.detail.TrendChartScreen
import fr.candelaresi.serelina.ui.units.LocalUnits

/**
 * Les onglets, une fois connecté : quel écran pour chaque destination. Sans appel : la page de démonstration l'affiche
 * avec ses exemples, comme [ConnectedMain] avec le serveur.
 *
 * Aujourd'hui, la saisie, le Journal et les Tendances sont vrais. Le reste (paquet `provisional`) attend C-209 à C-211.
 *
 * [onNight] : les barres du système suivent le thème Nuit. [opening] : la fleur de l'ouverture, qui peut cacher tout ça.
 * [banner] : l'annonce en cours, en tête d'Aujourd'hui.
 */
@Composable
internal fun MainScreen(
    data: MainData,
    actions: MainActions,
    mode: ThemeMode,
    settings: ProvisionalSettings,
    onNight: (Boolean) -> Unit,
    navigator: Navigator = rememberNavigator(),
    opening: Opening = remember { Opening(starting = false) },
    banner: @Composable () -> Unit = {},
) {
    // Aussi quand on choisit « Nuit » dans les Réglages provisoires, pour l'essayer à toute heure.
    val passage = rememberNightPassage(data.person.id, data.night || mode == ThemeMode.Night, wait = navigator.panel != null, opening.covered)
    val night = passage.night
    LaunchedEffect(night) { onNight(night) }
    AutomaticPanels(navigator, data, actions)
    CompositionLocalProvider(LocalHouseholdClock provides data.clock, LocalUnits provides data.units) {
        MainTheme(passage, mode) {
            // Pour tous les écrans du Journal. Une autre personne : il repart d'aujourd'hui.
            var place by rememberSerializable(data.person.id, stateSerializer = JournalPlace.serializer()) { mutableStateOf(JournalPlace()) }
            val journal = place.within(data.journal.groups)
            // Gardée d'un graphique à l'autre, et d'une personne à l'autre.
            var period by rememberSaveable { mutableStateOf(TrendPeriod.Week) }
            val timers = data.today.today?.timers.orEmpty()
            val today = rememberShownToday(data, night)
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
                    is Screen.Root -> RootScreen(screen.tab, navigator, data, today, actions, journal, night, { place = it }, period, { period = it }, banner)
                    Screen.EditCards -> EditCardsScreen(data.cards, data.cardsProblem, actions.onCards, actions.onRetryCards) { navigator.back(screen) }
                    is Screen.JournalEntry -> EntryScreen(screen.eventId, navigator, data.journal, journal)
                    is Screen.JournalAdd -> AddScreen(screen, navigator, data.journal, journal)
                    is Screen.TrendChart -> TrendChartScreen(screen, navigator, data.trends, period) { period = it }
                    Screen.CustomizeTrends -> CustomizeScreen(data.trends, period) { navigator.back(screen) }
                    Screen.Growth -> GrowthScreen(navigator, data.trends.growth)
                    is Screen.Member -> MemberScreen(screen.index) { navigator.back(screen) }
                    Screen.Settings -> SettingsScreen(settings, navigator)
                }
            }
        }
    }
}

/** Le rappel d'un minuteur, hors d'Aujourd'hui. */
@Composable
private fun reminderOf(event: EventResponse, actions: TodayActions) =
    RunningTimer(event.id, event.kind?.timer ?: TimerKind.Other, shortTimerTitle(event), event.chrono, stopping = actions.isBusy(event, TimerAction.Stop))
