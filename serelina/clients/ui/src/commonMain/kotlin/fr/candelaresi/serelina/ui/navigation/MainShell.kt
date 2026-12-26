package fr.candelaresi.serelina.ui.navigation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import fr.candelaresi.serelina.ui.components.Appearing
import fr.candelaresi.serelina.ui.components.ShownPerson
import fr.candelaresi.serelina.ui.components.unreachable
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space

/**
 * La coquille de l'app une fois connecté : la navigation autour, l'écran de l'onglet au milieu, la saisie par-dessus.
 *
 * Elle suit la largeur en direct. Ses morceaux gardent leur place dans le code, ce qui suffit à Compose pour garder leur
 * état : tourner la tablette ou redimensionner la fenêtre ne perd ni le défilement, ni la saisie en cours.
 *
 * [person] : la personne affichée. [tabs] : faux pour un aidant. [night] : la plage de nuit, où les barres s'effacent.
 * [note] : un mot posé sur l'écran, au-dessus de la barre d'onglets ; en haut la nuit.
 */
@Composable
internal fun MainShell(
    navigator: Navigator,
    person: ShownPerson,
    panels: PanelContents,
    tabs: Boolean = true,
    timers: List<RunningTimer> = emptyList(),
    onStopTimer: (RunningTimer) -> Unit = {},
    night: Boolean = false,
    note: @Composable (Modifier) -> Unit = {},
    screen: @Composable (Screen) -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().background(Serelina.surface.background)) {
    val layout = AppLayout(maxWidth, tabs)
    // Un aidant n'a qu'Aujourd'hui : c'est là qu'il note. Ses Réglages n'ont pas ce bouton.
    val floatingLog = !tabs && navigator.current == Screen.Root(Tab.Today)
    val onPerson = { navigator.openPanel(Panel.People) }
    val onLog = { navigator.openPanel(Panel.Log()) }
    // Aujourd'hui montre les minuteurs dans une carte : leur rappel ne sert qu'ailleurs. Un aidant, qui n'a que cet
    // écran, n'a pas de rappel.
    fun remindersOn(tab: Tab) = timers.takeIf { navigator.stack(tab).last() != Screen.Root(Tab.Today) }.orEmpty()
    val reminders = remindersOn(navigator.tab)
    // Sur téléphone, les Réglages prennent tout l'écran : on en sort par le retour, pas par un onglet.
    val tabBar = layout.navigation == NavigationKind.TabBar && !navigator.inSettings
    val barBelow = tabBar || (layout.navigation == NavigationKind.TabBar && reminders.isNotEmpty())
    val currentOnStop by rememberUpdatedState(onStopTimer)
    val onTimer = navigator::showToday

    // En large, « Changer de personne » est un menu de la barre latérale (planche H10.8), pas le panneau de droite.
    val peopleMenu = layout.navigation == NavigationKind.Sidebar && navigator.panel == Panel.People
    val panel = navigator.panel.takeUnless { peopleMenu }
    val panelOpenBeside = layout.panelBeside && panel != null
    val panelOpenOver = layout.window != WindowClass.Compact && !layout.panelBeside && panel != null
    // Sans `by` : lire la valeur ici recalculerait l'écran à chaque image du glissement.
    val besideWidth = animateDpAsState(if (panelOpenBeside) PanelWidth else 0.dp, tween(PANEL_MILLIS))
    val twoPanes by remember(layout) { derivedStateOf { layout.twoPanes(besideWidth.value) } }

    BackToToday(navigator)
    Row(
        Modifier.fillMaxSize().then(if (panelOpenOver) Modifier.unreachable() else Modifier),
    ) {
        if (layout.navigation == NavigationKind.Rail) NavRail(navigator.tab, navigator::select, onLog, night)
        if (layout.navigation == NavigationKind.Sidebar) {
            Sidebar(
                // Les Réglages, ouverts depuis la personne, ne sont dans aucun onglet (planche H10.9).
                navigator.tab.takeUnless { navigator.inSettings },
                navigator::select,
                onLog,
                person,
                onPerson,
                night,
                people = { PeoplePopup(peopleMenu, panels, navigator::closePanel) },
            ) { TimerReminders(reminders, onTimer, onStopTimer) }
        }
        Column(Modifier.weight(1f)) {
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().contentInsets(layout.navigation, barBelow, panelOpenBeside)) {
                // En large, la personne est en bas de la barre latérale. Un aidant n'en a pas : il garde son avatar.
                val shownPerson = person.takeIf { layout.navigation != NavigationKind.Sidebar }
                TabScreens(
                    navigator,
                    twoPanes,
                    large = layout.window == WindowClass.Large,
                    context = { tab ->
                        // Sur téléphone, le rappel est juste au-dessus de la barre d'onglets.
                        val topTimers = remindersOn(tab).takeIf { layout.navigation == NavigationKind.Rail }.orEmpty()
                        remember(layout.window, shownPerson, topTimers, floatingLog) {
                            ScreenContext(
                                layout.window,
                                bottomSpace = if (floatingLog) floatingLogSpace(layout.window) else 0.dp,
                                person = shownPerson,
                                onPerson = onPerson,
                                timers = { MiniTimers(topTimers, onTimer, { currentOnStop(it) }) },
                            )
                        }
                    },
                    screen,
                )
                if (floatingLog) FloatingLogButton(layout.window, night, onLog)
                note(
                    when {
                        // La nuit, le bas de l'écran est aux gros boutons.
                        night -> Modifier.align(Alignment.TopCenter).windowInsetsPadding(barInsets.only(WindowInsetsSides.Top))
                        barBelow -> Modifier.align(Alignment.BottomCenter)
                        else -> Modifier.align(Alignment.BottomCenter).windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom))
                            .padding(bottom = if (floatingLog) floatingLogSpace(layout.window) else 0.dp)
                    },
                )
            }
            if (layout.navigation == NavigationKind.TabBar) {
                Appearing(reminders.ifEmpty { null }) {
                    // Sans barre d'onglets dessous, le rappel évite lui-même celle du système.
                    val bottom = if (tabBar) Modifier else Modifier.windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom))
                    MiniTimers(it, onTimer, onStopTimer, bottom.padding(horizontal = Space.l).padding(bottom = Space.s))
                }
                Appearing(Unit.takeIf { tabBar }) { TabBar(navigator.tab, navigator::select, onLog, night) }
            }
        }
        PanelSpace(besideWidth)
    }
    PanelScrim(panelOpenOver, navigator::closePanel)
    // Sous `key`, il passe toujours après le retour de l'onglet affiché : le panneau se ferme d'abord.
    key(navigator.tab) { PanelBackHandler(navigator, enabled = panelOpenOver || (panelOpenBeside && !backIsAlwaysSwipe)) }
    PanelHost(panel, layout, panels, navigator::closePanel)
}

/**
 * Évite l'encoche et les barres du système. Pas du côté où une barre ou le panneau l'évite déjà, ni en bas : le contenu
 * défile dessous, ou ce qui est sous lui s'en charge ([barBelow]).
 */
@Composable
private fun Modifier.contentInsets(navigation: NavigationKind, barBelow: Boolean, panelOpenBeside: Boolean): Modifier {
    val insets = barInsets
    val start = if (navigation == NavigationKind.Rail || navigation == NavigationKind.Sidebar) insets.exclude(insets.only(WindowInsetsSides.Start)) else insets
    val sides = if (panelOpenBeside) start.exclude(insets.only(WindowInsetsSides.End)) else start
    return windowInsetsPadding(sides.only(WindowInsetsSides.Horizontal))
        .then(if (barBelow) Modifier.consumeWindowInsets(insets.only(WindowInsetsSides.Bottom)) else Modifier)
}

/** Sur Android, le retour depuis un autre onglet mène à Aujourd'hui avant de quitter l'app. Pas d'équivalent sur iPhone. */
@Composable
private fun BackToToday(navigator: Navigator) {
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = backLeadsToToday && navigator.tab != Tab.Today,
    ) { navigator.select(Tab.Today) }
}
