package fr.candelaresi.serelina.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPopTransitionSpec
import androidx.navigation3.ui.defaultTransitionSpec
import fr.candelaresi.serelina.ui.components.Fading
import kotlinx.coroutines.selects.select

/**
 * L'écran ouvert dans l'onglet affiché.
 *
 * Navigation 3 anime l'ouverture et le retour comme le fait chaque plateforme, et fournit le geste : sur iPhone, glisser
 * depuis le bord gauche tire l'écran précédent sous le doigt ; sur Android, c'est le geste du téléphone.
 *
 * [context] : par onglet, pour que celui qui s'efface garde son en-tête.
 */
@Composable
internal fun TabScreens(
    navigator: Navigator,
    twoPanes: Boolean,
    large: Boolean,
    context: @Composable (Tab) -> ScreenContext,
    screen: @Composable (Screen) -> Unit,
) {
    val currentScreen by rememberUpdatedState(screen)
    // Les quatre piles restent là, même hors de l'écran : chaque onglet garde son défilement et ses saisies.
    val entries = Tab.entries.associateWith { tab ->
        key(tab) {
            rememberDecoratedNavEntries(
                navigator.stack(tab),
                entryDecorators(),
            ) { route ->
                // La clé porte l'onglet : le même écran ouvert dans deux onglets y a deux états.
                NavEntry(route, contentKey = "$tab/$route", metadata = paneMetadata(route)) { currentScreen(it) }
            }
        }
    }
    val strategies = remember(twoPanes, large) { listOf(ListDetailStrategy(twoPanes, large)) }
    // Un affichage par onglet. Il change en fondu, d'où qu'on vienne (barre, carte, rappel d'un minuteur) : un
    // glissement dirait qu'on peut revenir, et gêne qui a réduit les animations.
    Fading(navigator.tab, key = { it }) { tab ->
        CompositionLocalProvider(LocalScreenContext provides context(tab)) {
            NavDisplay(
                entries.getValue(tab),
                sceneStrategies = strategies,
                transitionSpec = unlessResized(defaultTransitionSpec()),
                popTransitionSpec = unlessResized(defaultPopTransitionSpec()),
                // Pendant le fondu, le geste atteint encore l'onglet qui s'efface : il ramène alors à lui.
                onBack = { if (tab == navigator.tab) navigator.back() else navigator.select(tab) },
            )
        }
    }
}

/**
 * Ce que chaque écran de la pile garde pour lui, jusqu'à ce qu'on en sorte : ce qu'on y a tapé (`rememberSaveable`) et
 * son `ViewModel`. Navigation 3 ne garde que le premier d'office.
 */
@Composable
internal fun <T : Any> entryDecorators(): List<NavEntryDecorator<T>> =
    listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator())

private typealias SceneTransition = AnimatedContentTransitionScope<Scene<Screen>>.() -> ContentTransform

/** Déplier le téléphone réunit la liste et le détail : le même écran, autrement. Rien ne doit glisser. */
private fun unlessResized(transition: SceneTransition): SceneTransition = {
    if (initialState.entries.last().contentKey == targetState.entries.last().contentKey) {
        ContentTransform(EnterTransition.None, ExitTransition.None)
    } else {
        transition()
    }
}
