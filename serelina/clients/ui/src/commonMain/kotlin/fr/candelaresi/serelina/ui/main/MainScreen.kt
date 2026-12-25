package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.components.TimerKind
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
import fr.candelaresi.serelina.ui.journal.entry.EntryScreen
import fr.candelaresi.serelina.ui.journal.slot.AddScreen
import fr.candelaresi.serelina.ui.navigation.MainShell
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.RunningTimer
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.rememberNavigator
import fr.candelaresi.serelina.ui.opening.NightPassageScreen
import fr.candelaresi.serelina.ui.opening.Opening
import fr.candelaresi.serelina.ui.opening.UpdatingNote
import fr.candelaresi.serelina.ui.opening.rememberNightPassage
import fr.candelaresi.serelina.ui.provisional.MemberScreen
import fr.candelaresi.serelina.ui.provisional.ProvisionalSettings
import fr.candelaresi.serelina.ui.provisional.SettingsScreen
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode
import fr.candelaresi.serelina.ui.time.LocalHouseholdClock
import fr.candelaresi.serelina.ui.today.EditCardsScreen
import fr.candelaresi.serelina.ui.today.TodayActions
import fr.candelaresi.serelina.ui.today.TodayState
import fr.candelaresi.serelina.ui.today.isBusy
import fr.candelaresi.serelina.ui.units.LocalUnits
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Les onglets, une fois connecté : quel écran pour chaque destination. Sans appel : la page de démonstration l'affiche
 * avec ses exemples, comme [ConnectedMain] avec le serveur.
 *
 * Aujourd'hui, la saisie et le Journal sont vrais. Le reste (paquet `provisional`) attend C-208 à C-211. [onNight] : les barres du système
 * suivent le thème Nuit. [opening] : la fleur de l'ouverture, qui peut cacher tout ça. [banner] : l'annonce en cours, en tête d'Aujourd'hui.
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
    val passage = rememberNightPassage(data.night || mode == ThemeMode.Night, wait = navigator.panel != null, opening.covered)
    val night = passage.night
    LaunchedEffect(night) { onNight(night) }
    CompositionLocalProvider(LocalHouseholdClock provides data.clock, LocalUnits provides data.units) {
        val dayMode = rememberDayMode(mode)
        SerelinaTheme(if (night) ThemeMode.Night else dayMode) {
            NightPassageScreen(passage, (if (passage.ground) ThemeMode.Night else dayMode).colors.page.background) {
                // Pour tous les écrans du Journal. Une autre personne : il repart d'aujourd'hui.
                var place by rememberSerializable(data.person.id, stateSerializer = JournalPlace.serializer()) { mutableStateOf(JournalPlace()) }
                val journal = place.within(data.journal.groups)
                val timers = data.today.today?.timers.orEmpty()
                val dayToday = rememberDayToday(data)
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
                    note = { UpdatingNote(opening.updating, it) },
                ) { screen ->
                    when (screen) {
                        is Screen.Root -> RootScreen(screen.tab, navigator, data, actions, journal, night, dayToday, { place = it }, banner)
                        Screen.EditCards -> EditCardsScreen(data.cards, data.cardsProblem, actions.onCards, actions.onRetryCards) { navigator.back(screen) }
                        is Screen.JournalEntry -> EntryScreen(screen.eventId, navigator, data.journal, journal)
                        is Screen.JournalAdd -> AddScreen(screen, navigator, data.journal, journal)
                        is Screen.Member -> MemberScreen(screen.index) { navigator.back(screen) }
                        Screen.Settings -> SettingsScreen(settings, navigator)
                    }
                }
            }
        }
    }
}

/** Le thème choisi pour le jour. « Nuit », dans les Réglages provisoires, ne le change pas : il sert encore au passage. */
@Composable
private fun rememberDayMode(mode: ThemeMode): ThemeMode {
    var day by remember { mutableStateOf(if (mode == ThemeMode.Night) ThemeMode.Light else mode) }
    if (mode != ThemeMode.Night) day = mode
    return day
}

/** Le soir, le serveur ne donne plus que le bloc de nuit : l'écran de jour garde sa dernière réponse, le temps de partir. */
@Composable
private fun rememberDayToday(data: MainData): TodayState {
    var day by remember(data.person.id) { mutableStateOf(data.today) }
    if (!data.today.night || day.night) day = data.today
    return day
}

/** Combien de temps après sa fin on demande comment une tétée s'est passée. */
private val ASK_FEED_FOR = 10.minutes

private fun feedEndPanel(feed: EventResponse): Panel {
    fun seconds(side: Side) = feed.timeOn(side, feed.end ?: feed.start).inWholeSeconds
    return Panel.FeedEnd(feed.id, feed.personId, seconds(Side.Left), seconds(Side.Right))
}

/** Le rappel d'un minuteur, hors d'Aujourd'hui. */
@Composable
private fun reminderOf(event: EventResponse, actions: TodayActions) =
    RunningTimer(event.id, event.kind?.timer ?: TimerKind.Other, shortTimerTitle(event), event.chrono, stopping = actions.isBusy(event, TimerAction.Stop))
