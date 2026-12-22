package fr.candelaresi.serelina.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPopTransitionSpec
import androidx.navigation3.ui.defaultTransitionSpec

/**
 * L'écran ouvert dans l'onglet affiché.
 *
 * Navigation 3 anime l'ouverture et le retour comme le fait chaque plateforme, et fournit le geste : sur iPhone, glisser
 * depuis le bord gauche tire l'écran précédent sous le doigt ; sur Android, c'est le geste du téléphone.
 */
@Composable
internal fun TabScreens(navigator: Navigator, twoPanes: Boolean, screen: @Composable (Screen) -> Unit) {
    val currentScreen by rememberUpdatedState(screen)
    // Les quatre piles restent là, même hors de l'écran : chaque onglet garde son défilement et ses saisies.
    val entries = Tab.entries.associateWith { tab ->
        key(tab) {
            rememberDecoratedNavEntries(
                navigator.stack(tab),
                listOf(rememberSaveableStateHolderNavEntryDecorator()),
            ) { route -> NavEntry(route, metadata = paneMetadata(route)) { currentScreen(it) } }
        }
    }
    val strategies = remember(twoPanes) { listOf(ListDetailStrategy(twoPanes)) }
    // Un affichage par onglet : changer d'onglet est immédiat, sans glissement, comme sur iPhone.
    key(navigator.tab) {
        NavDisplay(
            entries.getValue(navigator.tab),
            sceneStrategies = strategies,
            transitionSpec = unlessResized(defaultTransitionSpec()),
            popTransitionSpec = unlessResized(defaultPopTransitionSpec()),
            onBack = { navigator.back() },
        )
    }
}

private typealias SceneTransition = AnimatedContentTransitionScope<Scene<Screen>>.() -> ContentTransform

/** Déplier le téléphone réunit la liste et le détail : le même écran, autrement. Rien ne doit glisser. */
private fun unlessResized(transition: SceneTransition): SceneTransition = {
    if (initialState.entries.last().contentKey == targetState.entries.last().contentKey) {
        ContentTransform(EnterTransition.None, ExitTransition.None)
    } else {
        transition()
    }
}
