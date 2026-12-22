package fr.candelaresi.serelina.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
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

/** Le temps que met le panneau de droite à entrer ou à sortir, comme une feuille. */
internal const val PANEL_MILLIS = 300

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
    val onPerson = { navigator.openPanel(Panel.People) }
    val onLog = { navigator.openPanel(Panel.Log) }
    // Aujourd'hui montre les minuteurs dans une carte : leur rappel ne sert qu'ailleurs.
    val reminders = timers.takeIf { navigator.current != Screen.Root(Tab.Today) }.orEmpty()
    val onTimer = { navigator.select(Tab.Today) }

    val panelBeside = layout.panelBeside && navigator.panel != null
    val panelOver = layout.window != WindowClass.Compact && !layout.panelBeside && navigator.panel != null
    val besideWidth by animateDpAsState(if (panelBeside) PanelWidth else 0.dp, tween(PANEL_MILLIS))

    BackToToday(navigator)
    Row(
        Modifier.fillMaxSize()
            // Sous un panneau qui l'assombrit, le lecteur d'écran ne doit plus atteindre l'écran.
            .then(if (panelOver) Modifier.clearAndSetSemantics {} else Modifier),
    ) {
        if (tabs && layout.window == WindowClass.Medium) NavRail(navigator.tab, navigator::select, onLog)
        if (tabs && layout.window == WindowClass.Large) {
            Sidebar(navigator.tab, navigator::select, onLog, person, onPerson) {
                TimerReminders(reminders, onTimer)
            }
        }
        val tabBar = tabs && layout.window == WindowClass.Compact
        Column(Modifier.weight(1f)) {
            Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().contentInsets(tabBar)) {
                val header = HeaderContext(
                    margin = layout.window.margin,
                    window = layout.window,
                    // En large, la personne est en bas de la barre latérale. Un aidant n'en a pas : il garde son avatar.
                    person = person.takeIf { layout.window != WindowClass.Large || !tabs },
                    onPerson = onPerson,
                    // Sur téléphone, le rappel est juste au-dessus de la barre d'onglets.
                    timers = { if (tabs && layout.window == WindowClass.Medium) MiniTimers(reminders, onTimer, onStopTimer) },
                )
                CompositionLocalProvider(LocalHeaderContext provides header) {
                    TabScreens(navigator, layout.twoPanes(besideWidth), screen)
                }
                if (!tabs) FloatingLogButton(layout.window, onLog)
            }
            if (tabBar) {
                MiniTimers(reminders, onTimer, onStopTimer, Modifier.padding(horizontal = Space.l).padding(bottom = Space.s))
                TabBar(navigator.tab, navigator::select, onLog)
            }
        }
        Spacer(Modifier.width(besideWidth))
    }
    Scrim(panelOver, navigator::closePanel)
    // Sous `key`, il passe toujours après le retour de l'onglet affiché : le panneau se ferme d'abord.
    key(navigator.tab) { PanelBackHandler(navigator, enabled = panelBeside || panelOver) }
    PanelHost(navigator.panel, layout, panels, navigator::closePanel)
}

/** Évite l'encoche et les barres du système, sauf en bas : le contenu défile dessous, ou la barre d'onglets s'en charge. */
@Composable
private fun Modifier.contentInsets(tabBar: Boolean): Modifier {
    val insets = barInsets
    return windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal))
        .then(if (tabBar) Modifier.consumeWindowInsets(insets.only(WindowInsetsSides.Bottom)) else Modifier)
}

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

/** Le « + Noter » d'un aidant, qui n'a pas d'onglets : centré sur téléphone, à droite ailleurs (H1.11, H10.10). */
@Composable
private fun FloatingLogButton(window: WindowClass, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .windowInsetsPadding(barInsets.only(WindowInsetsSides.Bottom))
            .padding(if (window == WindowClass.Compact) Space.xl else window.margin),
        contentAlignment = if (window == WindowClass.Compact) Alignment.BottomCenter else Alignment.BottomEnd,
    ) {
        PrimaryButton(stringResource(Res.string.action_log), onClick, size = ButtonSize.Floating, icon = Res.drawable.ic_plus)
    }
}
