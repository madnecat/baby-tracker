package fr.candelaresi.serelina.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import fr.candelaresi.serelina.ui.components.Sheet
import fr.candelaresi.serelina.ui.components.SidePanel
import fr.candelaresi.serelina.ui.theme.Shapes

/** Ce qu'affiche chaque [Panel], sans savoir s'il est dans une feuille ou dans le panneau de droite. */
internal interface PanelContents {
    @Composable
    fun title(panel: Panel): String

    /** Pour qui l'on note, dans l'en-tête ; `null` quand le panneau ne concerne personne en particulier. */
    fun person(panel: Panel): String?

    /** [close] : à appeler par un bouton qui ferme, comme « Enregistrer ». */
    @Composable
    fun ColumnScope.Content(panel: Panel, close: () -> Unit)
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

    val currentContents by rememberUpdatedState(contents)
    // Plier un téléphone Android recrée tout l'écran : seul ce qui est sauvegardé ici survit au passage de l'un à l'autre.
    val saved = rememberSaveableStateHolder()
    LaunchedEffect(panel) { Panel.entries.filter { it != panel }.forEach { saved.removeState(it.name) } }
    // Un contenu qui change d'endroit avec son état, de la feuille au panneau.
    val movable = remember {
        movableContentOf<ColumnScope, Panel, () -> Unit> { scope, which, close ->
            saved.SaveableStateProvider(which.name) { with(currentContents) { scope.Content(which, close) } }
        }
    }
    val title = contents.title(shown)
    val person = contents.person(shown)
    val compact = layout.window == WindowClass.Compact
    if (compact) {
        if (panel != null) Sheet(title, onDismiss = onClose, person = person) { close -> movable(this, shown, close) }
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
                person,
                closing = panel == null,
                onClose,
                Modifier.width(PanelWidth).focusRequester(focus).focusGroup().then(shape).barSurface(Edge.Start),
            ) { close -> movable(this, shown, close) }
        }
    }
}
