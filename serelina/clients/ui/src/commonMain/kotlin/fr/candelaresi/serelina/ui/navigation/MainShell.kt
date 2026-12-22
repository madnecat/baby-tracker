package fr.candelaresi.serelina.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import fr.candelaresi.serelina.ui.components.ButtonSize
import fr.candelaresi.serelina.ui.components.PrimaryButton
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.action_log
import fr.candelaresi.serelina.ui.resources.ic_plus
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Space
import org.jetbrains.compose.resources.stringResource

/**
 * La coquille de l'app une fois connecté : la navigation autour, l'écran de l'onglet au milieu, la saisie par-dessus.
 *
 * Elle suit la largeur en direct. Ses morceaux gardent leur place dans le code, ce qui suffit à Compose pour garder leur
 * état : tourner la tablette ou redimensionner la fenêtre ne perd ni le défilement, ni la saisie en cours.
 *
 * [person] : la personne affichée, ou l'aidant lui-même. [tabs] : faux pour un aidant.
 */
@Composable
internal fun MainShell(
    navigator: Navigator,
    person: String,
    panels: PanelContents,
    tabs: Boolean = true,
    timers: List<RunningTimer> = emptyList(),
    onStopTimer: (RunningTimer) -> Unit = {},
    screen: @Composable (Screen) -> Unit,
) = BoxWithConstraints(Modifier.fillMaxSize().background(Serelina.surface.background)) {
    val layout = AppLayout(maxWidth, tabs)
    // Un aidant n'a qu'Aujourd'hui : c'est là qu'il note. Ses Réglages n'ont pas ce bouton.
    val floatingLog = !tabs && navigator.current == Screen.Root(Tab.Today)
    val onPerson = { navigator.openPanel(Panel.People) }
    val onLog = { navigator.openPanel(Panel.Log) }
    // Aujourd'hui montre les minuteurs dans une carte : leur rappel ne sert qu'ailleurs.
    val reminders = timers.takeIf { navigator.current != Screen.Root(Tab.Today) }.orEmpty()
    val currentOnStop by rememberUpdatedState(onStopTimer)
    val onTimer = { navigator.select(Tab.Today) }

    val panelBeside = layout.panelBeside && navigator.panel != null
    val panelOver = layout.window != WindowClass.Compact && !layout.panelBeside && navigator.panel != null
    // Lue seulement par la mise en page et par `derivedStateOf` : l'écran n'est pas recalculé à chaque image du glissement.
    val besideWidth = animateDpAsState(if (panelBeside) PanelWidth else 0.dp, tween(PANEL_MILLIS))
    val twoPanes by remember(layout) { derivedStateOf { layout.twoPanes(besideWidth.value) } }

    BackToToday(navigator)
    Row(
        Modifier.fillMaxSize()
            .then(if (panelOver) Modifier.unreachable() else Modifier),
    ) {
        if (tabs && layout.window == WindowClass.Medium) NavRail(navigator.tab, navigator::select, onLog)
        if (tabs && layout.window == WindowClass.Large) {
            Sidebar(navigator.tab, navigator::select, onLog, person, onPerson) {
                TimerReminders(reminders, onTimer)
            }
        }
        val tabBar = tabs && layout.window == WindowClass.Compact
        Column(Modifier.weight(1f)) {
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().contentInsets(layout.window, tabs, panelBeside)) {
                // En large, la personne est en bas de la barre latérale. Un aidant n'en a pas : il garde son avatar.
                val shownPerson = person.takeIf { layout.window != WindowClass.Large || !tabs }
                // Sur téléphone, le rappel est juste au-dessus de la barre d'onglets.
                val topTimers = reminders.takeIf { tabs && layout.window == WindowClass.Medium }.orEmpty()
                val context = remember(layout.window, shownPerson, topTimers, floatingLog) {
                    ScreenContext(
                        layout.window,
                        bottomSpace = if (floatingLog) ButtonSize.Floating.minHeight + floatingMargin(layout.window) else 0.dp,
                        person = shownPerson,
                        onPerson = onPerson,
                        timers = { MiniTimers(topTimers, onTimer, { currentOnStop(it) }) },
                    )
                }
                CompositionLocalProvider(LocalScreenContext provides context) {
                    TabScreens(navigator, twoPanes, screen)
                }
                if (floatingLog) FloatingLogButton(layout.window, onLog)
            }
            if (tabBar) {
                MiniTimers(reminders, onTimer, onStopTimer, Modifier.padding(horizontal = Space.l).padding(bottom = Space.s))
                TabBar(navigator.tab, navigator::select, onLog)
            }
        }
        Spacer(
            Modifier.layout { measurable, _ ->
                val width = besideWidth.value.roundToPx()
                val space = measurable.measure(Constraints.fixedWidth(width))
                layout(width, 0) { space.place(0, 0) }
            },
        )
    }
    Scrim(panelOver, navigator::closePanel)
    // Sous `key`, il passe toujours après le retour de l'onglet affiché : le panneau se ferme d'abord.
    key(navigator.tab) { PanelBackHandler(navigator, enabled = panelOver || (panelBeside && !backIsAlwaysSwipe)) }
    PanelHost(navigator.panel, layout, panels, navigator::closePanel)
}

/**
 * Évite l'encoche et les barres du système. Pas du côté où une barre ou le panneau l'évite déjà, ni en bas : le contenu
 * défile dessous, ou la barre d'onglets s'en charge.
 */
@Composable
private fun Modifier.contentInsets(window: WindowClass, tabs: Boolean, panelBeside: Boolean): Modifier {
    val insets = barInsets
    val tabBar = tabs && window == WindowClass.Compact
    val start = if (tabs && !tabBar) insets.exclude(insets.only(WindowInsetsSides.Start)) else insets
    val sides = if (panelBeside) start.exclude(insets.only(WindowInsetsSides.End)) else start
    return windowInsetsPadding(sides.only(WindowInsetsSides.Horizontal))
        .then(if (tabBar) Modifier.consumeWindowInsets(insets.only(WindowInsetsSides.Bottom)) else Modifier)
}

/** Sous un panneau qui l'assombrit, ni le lecteur d'écran ni la touche Tab ne doivent atteindre l'écran. */
private fun Modifier.unreachable() =
    clearAndSetSemantics {}.focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()

/** Sur Android, le retour depuis un autre onglet mène à Aujourd'hui avant de quitter l'app. Pas d'équivalent sur iPhone. */
@Composable
private fun BackToToday(navigator: Navigator) {
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = backLeadsToToday && navigator.tab != Tab.Today,
    ) { navigator.select(Tab.Today) }
}

/** Le retour d'Android et la touche Échap ferment le panneau. La feuille du téléphone le fait d'elle-même. */
@Composable
private fun PanelBackHandler(navigator: Navigator, enabled: Boolean) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = enabled) {
        navigator.closePanel()
    }
}

/** Ce qui assombrit l'écran derrière le panneau, en largeur moyenne. Le toucher ferme le panneau. */
@Composable
private fun Scrim(visible: Boolean, onClick: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(PANEL_MILLIS)), exit = fadeOut(tween(PANEL_MILLIS))) {
        Box(
            Modifier.fillMaxSize().background(Serelina.colors.scrim)
                .pointerInput(Unit) { detectTapGestures { onClick() } },
        )
    }
}

private fun floatingMargin(window: WindowClass) = if (window == WindowClass.Compact) Space.xl else window.margin

/** Le « + Noter » d'un aidant, qui n'a pas d'onglets : centré sur téléphone, à droite ailleurs (H1.11, H10.10). */
@Composable
private fun FloatingLogButton(window: WindowClass, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom))
            .padding(floatingMargin(window)),
        contentAlignment = if (window == WindowClass.Compact) Alignment.BottomCenter else Alignment.BottomEnd,
    ) {
        val size = if (window == WindowClass.Compact) ButtonSize.FloatingPhone else ButtonSize.Floating
        PrimaryButton(stringResource(Res.string.action_log), onClick, size = size, icon = Res.drawable.ic_plus)
    }
}
