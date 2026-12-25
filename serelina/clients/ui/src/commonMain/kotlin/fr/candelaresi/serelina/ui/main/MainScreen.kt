package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.child.childSex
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
import fr.candelaresi.serelina.ui.journal.JournalPlace
import fr.candelaresi.serelina.ui.journal.JournalScreen
import fr.candelaresi.serelina.ui.journal.entry.EntryScreen
import fr.candelaresi.serelina.ui.journal.slot.AddScreen
import fr.candelaresi.serelina.ui.journal.slot.HoursScreen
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
import fr.candelaresi.serelina.ui.provisional.MemberScreen
import fr.candelaresi.serelina.ui.provisional.ProvisionalSettings
import fr.candelaresi.serelina.ui.provisional.SettingsScreen
import fr.candelaresi.serelina.ui.provisional.TrendsScreen
import fr.candelaresi.serelina.ui.provisional.asAtNight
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
 * Aujourd'hui, la saisie et le Journal sont vrais. Le reste (paquet `provisional`) attend C-208 à C-211. [onNight] : les barres du système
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
    // Aussi quand on choisit « Nuit » dans les Réglages provisoires, pour l'essayer à toute heure.
    val night = data.night || mode == ThemeMode.Night
    LaunchedEffect(night) { onNight(night) }
    CompositionLocalProvider(LocalHouseholdClock provides data.clock, LocalUnits provides data.units) {
        SerelinaTheme(if (night) ThemeMode.Night else mode) {
            // Pour tous les écrans du Journal. Une autre personne : il repart d'aujourd'hui.
            var place by rememberSerializable(data.person.id, stateSerializer = JournalPlace.serializer()) { mutableStateOf(JournalPlace()) }
            val journal = place.within(data.journal.groups)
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
                MainPanels(navigator, data, actions, journal),
                tabs = data.hasTabs,
                timers = timers.inTimerOrder().map { reminderOf(it, actions.today) },
                onStopTimer = { stopped -> timers.find { it.id == stopped.id }?.let { actions.today.timer(it, TimerAction.Stop) } },
                night = night,
            ) { screen ->
                when (screen) {
                    is Screen.Root -> RootScreen(screen.tab, navigator, data, actions, journal, night, { place = it }, banner)
                    Screen.EditCards -> EditCardsScreen(data.cards, data.cardsProblem, actions.onCards, actions.onRetryCards) { navigator.back(screen) }
                    is Screen.JournalEntry -> EntryScreen(screen.eventId, navigator, data.journal, journal)
                    is Screen.JournalHours -> HoursScreen(screen.eventId, navigator, data.journal, journal)
                    is Screen.JournalAdd -> AddScreen(screen, navigator, data.journal, journal)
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
private fun RootScreen(tab: Tab, navigator: Navigator, data: MainData, actions: MainActions, journal: JournalPlace, night: Boolean, onJournal: (JournalPlace) -> Unit, banner: @Composable () -> Unit) {
    if (data.people.children.isEmpty() && tab != Tab.Household) return NoChildTab(tab, data, actions)
    when (tab) {
        Tab.Today -> {
            val child = data.person.isChild && !data.person.isExpected
            val today = if (night && child) data.today.asAtNight(data.clock) else data.today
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

private fun feedEndPanel(feed: EventResponse): Panel {
    fun seconds(side: Side) = feed.timeOn(side, feed.end ?: feed.start).inWholeSeconds
    return Panel.FeedEnd(feed.id, feed.personId, seconds(Side.Left), seconds(Side.Right))
}

/** Le rappel d'un minuteur, hors d'Aujourd'hui. */
@Composable
private fun reminderOf(event: EventResponse, actions: TodayActions) =
    RunningTimer(event.id, event.kind?.timer ?: TimerKind.Other, shortTimerTitle(event), event.chrono, stopping = actions.isBusy(event, TimerAction.Stop))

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
