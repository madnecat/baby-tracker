package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import fr.candelaresi.serelina.ui.theme.Space

private const val IS_LIST = "serelina.list"
private const val IS_DETAIL = "serelina.detail"

/** Ce que [ListDetailStrategy] a besoin de savoir d'un écran. Navigation 3 ne lui montre pas la route elle-même. */
internal fun paneMetadata(screen: Screen): Map<String, Any> = mapOf(IS_LIST to screen.isList, IS_DETAIL to screen.isDetail)

private fun NavEntry<*>.has(flag: String) = metadata[flag] == true

/** Le détail à afficher à côté de la liste. */
private class SidePane(val detail: NavEntry<Screen>?)

// `null` : la liste et le détail ne tiennent pas ensemble, chacun est un écran.
private val LocalSidePane = compositionLocalOf<SidePane?> { null }

/** Vrai dans un détail affiché à côté de sa liste : ni titre d'écran, ni retour. */
internal val LocalInSidePane = compositionLocalOf { false }

/**
 * Réunit une liste et son détail en un seul affichage quand [twoPanes]. Sinon, chacun prend tout l'écran.
 *
 * La pile ne change pas d'un cas à l'autre : ouvrir un pliant fait passer le détail à droite, sans rien perdre.
 */
internal class ListDetailStrategy(private val twoPanes: Boolean) : SceneStrategy<Screen> {
    override fun SceneStrategyScope<Screen>.calculateScene(entries: List<NavEntry<Screen>>): Scene<Screen>? {
        if (!twoPanes) return null
        val detail = entries.last().takeIf { it.has(IS_DETAIL) }
        val before = if (detail == null) entries else entries.dropLast(1)
        val list = before.lastOrNull()?.takeIf { it.has(IS_LIST) } ?: return null
        return ListDetailScene(list, detail, previousEntries = before.dropLast(1))
    }
}

/** [previousEntries] saute le détail : liste et détail étant visibles ensemble, revenir en arrière quitte les deux. */
private data class ListDetailScene(
    val list: NavEntry<Screen>,
    val detail: NavEntry<Screen>?,
    override val previousEntries: List<NavEntry<Screen>>,
) : Scene<Screen> {
    // Celle de la liste seule : changer de détail n'anime pas tout l'écran.
    override val key = list.contentKey
    override val entries = listOfNotNull(list, detail)
    override val content: @Composable () -> Unit = {
        CompositionLocalProvider(LocalSidePane provides SidePane(detail)) { list.Content() }
    }
}

/**
 * Le contenu d'un écran à liste : [list] seule, ou [list] à gauche et le détail choisi à droite. L'écran garde ainsi son
 * titre au-dessus des deux (planches H9.9 et H10.5). [placeholder] : rien n'est encore choisi.
 */
@Composable
internal fun ListDetail(
    modifier: Modifier = Modifier,
    placeholder: @Composable () -> Unit = {},
    list: @Composable () -> Unit,
) {
    val side = LocalSidePane.current
    Row(modifier.fillMaxSize(), Arrangement.spacedBy(Space.l)) {
        Box(Modifier.weight(1f).fillMaxHeight()) { list() }
        if (side != null) {
            Box(Modifier.weight(1.1f).fillMaxHeight()) {
                if (side.detail == null) placeholder()
                else CompositionLocalProvider(LocalInSidePane provides true) { side.detail.Content() }
            }
        }
    }
}
