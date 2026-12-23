package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.inTimerOrder
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.shortTimerTitle
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.timeOn
import fr.candelaresi.serelina.ui.navigation.MainShell
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.RunningTimer
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.navigation.rememberNavigator
import fr.candelaresi.serelina.ui.nochild.NoChildJournal
import fr.candelaresi.serelina.ui.nochild.NoChildToday
import fr.candelaresi.serelina.ui.nochild.NoChildTrends
import fr.candelaresi.serelina.ui.provisional.HouseholdScreen
import fr.candelaresi.serelina.ui.provisional.JournalEntryScreen
import fr.candelaresi.serelina.ui.provisional.JournalScreen
import fr.candelaresi.serelina.ui.provisional.MemberScreen
import fr.candelaresi.serelina.ui.provisional.ProvisionalSettings
import fr.candelaresi.serelina.ui.provisional.SettingsScreen
import fr.candelaresi.serelina.ui.provisional.TrendsScreen
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.today.EditCardsScreen
import fr.candelaresi.serelina.ui.today.TodayActions
import fr.candelaresi.serelina.ui.today.TodayDoors
import fr.candelaresi.serelina.ui.today.TodayPerson
import fr.candelaresi.serelina.ui.today.TodayScreen
import fr.candelaresi.serelina.ui.today.isBusy
import fr.candelaresi.serelina.ui.units.LocalUnits
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Les onglets, une fois connecté : quel écran pour chaque destination. Sans appel : la page de démonstration l'affiche
 * avec ses exemples, comme [ConnectedMain] avec le serveur.
 *
 * Aujourd'hui et la saisie sont vrais. Le reste (paquet `provisional`) attend C-207 à C-211. [onNight] : les barres du système
 * suivent le thème Nuit. [banner] : l'annonce en cours, en tête d'Aujourd'hui.
 */
@Composable
internal fun MainScreen(
    data: MainData,
    actions: MainActions,
    mode: ThemeMode,
    settings: ProvisionalSettings,
    onNight: (Boolean) -> Unit,
    navigator: Navigator = rememberNavigator(),
    banner: @Composable () -> Unit = {},
) {
    val night = data.night
    LaunchedEffect(night) { onNight(night) }
    CompositionLocalProvider(LocalHouseholdClock provides data.clock, LocalUnits provides data.units) {
        SerelinaTheme(if (night) ThemeMode.Night else mode) {
            val timers = data.today.today?.timers.orEmpty()
            // Un arrêt refusé depuis un autre onglet : Aujourd'hui dit pourquoi.
            LaunchedEffect(data.today.refused) { if (data.today.refused != null) navigator.showToday() }
            // Une tétée qu'on vient d'arrêter : dire comment elle s'est passée, sauf si une saisie est déjà en cours.
            val endedFeed = actions.today.endedFeed
            LaunchedEffect(endedFeed) {
                if (endedFeed == null) return@LaunchedEffect
                // Arrêtée pour une autre personne, puis retrouvée bien plus tard : la question ne se pose plus.
                val recent = endedFeed.end.let { it == null || data.clock.now() - it < ASK_FEED_FOR }
                if (recent && (navigator.panel == null || navigator.panel is Panel.Log)) navigator.openPanel(feedEndPanel(endedFeed))
                actions.today.endedFeedShown()
            }
            val idle = navigator.panel == null
            LaunchedEffect(data.unseen, idle) {
                if (data.unseen == null || !idle) return@LaunchedEffect
                navigator.openPanel(data.unseen)
                actions.onUnseenShown()
            }
            MainShell(
                navigator,
                shownPerson(data.person),
                MainPanels(navigator, data, actions),
                tabs = data.hasTabs,
                timers = timers.inTimerOrder().map { reminderOf(it, actions.today) },
                onStopTimer = { stopped -> timers.find { it.id == stopped.id }?.let { actions.today.timer(it, TimerAction.Stop) } },
                night = night,
            ) { screen ->
                when (screen) {
                    is Screen.Root -> RootScreen(screen.tab, navigator, data, actions, banner)
                    Screen.EditCards -> EditCardsScreen(data.cards, data.cardsProblem, actions.onCards, actions.onRetryCards) { navigator.back(screen) }
                    is Screen.JournalEntry -> JournalEntryScreen(screen.index) { navigator.back(screen) }
                    is Screen.Member -> MemberScreen(screen.index) { navigator.back(screen) }
                    Screen.Settings -> SettingsScreen(settings, navigator)
                }
            }
        }
    }
}

/** Combien de temps après sa fin on demande comment une tétée s'est passée. */
private val ASK_FEED_FOR = 10.minutes

@Composable
private fun RootScreen(tab: Tab, navigator: Navigator, data: MainData, actions: MainActions, banner: @Composable () -> Unit) {
    if (data.people.children.isEmpty() && tab != Tab.Household) return NoChildTab(tab, data, actions)
    when (tab) {
        Tab.Today -> TodayScreen(todayPerson(data), data.today, actions.today, todayDoors(navigator, data), data.night, banner)
        Tab.Journal -> JournalScreen(navigator)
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

private fun feedEndPanel(feed: EventResponse): Panel {
    fun seconds(side: Side) = feed.timeOn(side, feed.end ?: feed.start).inWholeSeconds
    return Panel.FeedEnd(feed.id, feed.personId, seconds(Side.Left), seconds(Side.Right))
}

/** Le rappel d'un minuteur, hors d'Aujourd'hui. */
@Composable
private fun reminderOf(event: EventResponse, actions: TodayActions) =
    RunningTimer(event.id, event.kind?.timer ?: TimerKind.Other, shortTimerTitle(event), event.chrono, stopping = actions.isBusy(event, TimerAction.Stop))

/** Un aidant n'a que cet écran : ses cartes ne mènent nulle part. Les poches viennent avec C-209 (Foyer et congélateur). */
private fun todayDoors(navigator: Navigator, data: MainData): TodayDoors {
    fun to(tab: Tab) = if (data.hasTabs) ({ navigator.select(tab) }) else null
    val editable = data.hasTabs && data.person.isChild && !data.person.isExpected
    return TodayDoors(
        onLog = { navigator.openPanel(Panel.Log()) },
        onBottle = { navigator.openPanel(Panel.Entry(EventKind.Bottle, data.person.id)) },
        onMedications = { navigator.openPanel(Panel.Medications(data.person.id)) },
        onBirth = if (data.hasTabs) ({ navigator.openPanel(Panel.Birth) }) else null,
        onJournal = to(Tab.Journal),
        onTrends = to(Tab.Trends),
        onFreezer = to(Tab.Household),
        onEditCards = if (editable) ({ navigator.open(Screen.EditCards) }) else null,
    )
}
