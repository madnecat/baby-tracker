package fr.candelaresi.serelina.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import fr.candelaresi.serelina.ui.api.with
import fr.candelaresi.serelina.ui.components.Fading
import fr.candelaresi.serelina.ui.components.Owner
import fr.candelaresi.serelina.ui.components.Sheet
import fr.candelaresi.serelina.ui.components.SidePanel
import fr.candelaresi.serelina.ui.components.ignoreTouches
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.Shapes
import fr.candelaresi.serelina.ui.theme.Space

/** Ce qu'affiche chaque [Panel], sans savoir s'il est dans une feuille ou dans le panneau de droite. */
internal interface PanelContents {
    @Composable
    fun title(panel: Panel): String

    /** Pour qui l'on note, dans l'en-tête ; `null` quand le panneau ne concerne personne en particulier. */
    @Composable
    fun owner(panel: Panel): Owner?

    /** [close] : à appeler par un bouton qui ferme, comme « Enregistrer ». */
    @Composable
    fun ColumnScope.Content(panel: Panel, close: () -> Unit)

    /** [Panel.People] dans le menu de la barre latérale, plus petit que dans une feuille. */
    @Composable
    fun ColumnScope.PeopleMenu(close: () -> Unit)
}

/** Le temps que met le panneau de droite à entrer ou à sortir, comme une feuille. */
internal const val PANEL_MILLIS = 300

/**
 * Affiche [panel] : une feuille qui monte du bas sur téléphone, un panneau à droite ailleurs.
 *
 * Passer de l'un à l'autre en ouvrant un pliant garde ce qui est en train d'être saisi.
 */
@Composable
internal fun PanelHost(panel: Panel?, layout: AppLayout, contents: PanelContents, onClose: () -> Unit) {
    // Pendant qu'il sort, le panneau montre encore ce qu'il montrait.
    var last by remember { mutableStateOf(panel) }
    if (panel != null) last = panel
    val shown = last ?: return

    val movable = rememberMovableContent(panel, contents)
    val title = contents.title(shown)
    val owner = contents.owner(shown)
    val compact = layout.window == WindowClass.Compact
    if (compact) {
        if (panel != null) Sheet(title, onDismiss = onClose, owner = owner) { close -> movable(this, shown, close) }
        // Pas de sortie animée du panneau ici : le contenu ne peut pas être à deux endroits à la fois.
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.CenterEnd) {
        AnimatedVisibility(
            panel != null,
            enter = slideInHorizontally(tween(PANEL_MILLIS)) { it },
            exit = slideOutHorizontally(tween(PANEL_MILLIS)) { it },
        ) {
            // Le clavier part de l'écran, où le bouton touché n'est plus utile, vers le panneau.
            val focus = remember { FocusRequester() }
            LaunchedEffect(shown) { focus.requestFocus() }
            // Posé par-dessus, il a des coins arrondis ; à côté, il touche les bords, comme la barre latérale.
            val shape = if (layout.panelBeside) Modifier else Modifier.clip(Shapes.panel)
            SidePanel(
                title,
                owner,
                closing = panel == null,
                onClose,
                Modifier.width(PanelWidth).focusRequester(focus).focusGroup().then(shape).barSurface(Edge.Start),
            ) { close -> movable(this, shown, close) }
        }
    }
}

/** Le contenu des panneaux, qui garde ce qui est saisi en passant de la feuille au panneau de droite. */
@Composable
private fun rememberMovableContent(
    panel: Panel?,
    contents: PanelContents,
): @Composable (ColumnScope, Panel, close: () -> Unit) -> Unit {
    val currentContents by rememberUpdatedState(contents)
    // Plier un téléphone Android recrée tout l'écran : seul ce qui est sauvegardé ici survit au passage de l'un à l'autre.
    val saved = rememberSaveableStateHolder()
    // Un panneau fermé ou remplacé oublie ce qu'on y a saisi : y revenir repart d'une feuille neuve.
    var place by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(panel?.place) {
        place?.takeIf { it != panel?.place }?.let(saved::removeState)
        place = panel?.place
    }
    // Un contenu qui change d'endroit avec son état, de la feuille au panneau.
    return remember {
        movableContentOf<ColumnScope, Panel, () -> Unit> { scope, which, close ->
            // Passer d'une feuille à l'autre fond son contenu ; la feuille, elle, reste ouverte.
            with(scope) {
                Fading(which, key = Panel::place, Modifier.fillMaxWidth()) { shown ->
                    saved.SaveableStateProvider(shown.place) {
                        // Celui qui s'efface ne répond plus : un double appui n'agit pas deux fois.
                        Column(Modifier.ignoreTouches(shown.place != which.place), Arrangement.spacedBy(Space.l)) {
                            with(currentContents) { Content(shown, close) }
                        }
                    }
                }
            }
        }
    }
}

/** Le retour d'Android et la touche Échap ferment le panneau. La feuille du téléphone le fait d'elle-même. */
@Composable
internal fun PanelBackHandler(navigator: Navigator, enabled: Boolean) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = enabled) {
        navigator.closePanel()
    }
}

/** Ce qui assombrit l'écran derrière le panneau, en largeur moyenne. Le toucher ferme le panneau. */
@Composable
internal fun PanelScrim(visible: Boolean, onClick: () -> Unit) {
    AnimatedVisibility(visible, enter = fadeIn(tween(PANEL_MILLIS)), exit = fadeOut(tween(PANEL_MILLIS))) {
        Box(
            Modifier.fillMaxSize().background(Serelina.colors.scrim)
                .pointerInput(Unit) { detectTapGestures { onClick() } },
        )
    }
}

/**
 * La place du panneau posé à côté de l'écran. Sa largeur est lue pendant la mise en page seulement : l'écran n'est pas
 * recalculé à chaque image du glissement.
 */
@Composable
internal fun PanelSpace(width: State<Dp>) = Spacer(
    Modifier.layout { measurable, _ ->
        val taken = width.value.roundToPx()
        val space = measurable.measure(Constraints.fixedWidth(taken))
        layout(taken, 0) { space.place(0, 0) }
    },
)
