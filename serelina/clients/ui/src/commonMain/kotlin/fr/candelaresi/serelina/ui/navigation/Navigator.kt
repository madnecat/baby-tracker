package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.savedstate.compose.serialization.serializers.SnapshotStateListSerializer
import kotlinx.serialization.builtins.nullable

/**
 * Où en est l'app : l'onglet affiché, les écrans ouverts dans chaque onglet, et le panneau.
 *
 * Chaque onglet garde sa pile : on y revient là où on l'avait laissé. Les écrans appellent ces fonctions, et l'affichage
 * suit.
 */
@Stable
internal class Navigator(
    tab: MutableState<Tab>,
    panel: MutableState<Panel?>,
    private val stacks: Map<Tab, SnapshotStateList<Screen>>,
) {
    // `by` délègue à l'état observé : lire `tab` dans un écran l'abonne à ses changements.
    var tab by tab
        private set

    var panel by panel
        private set

    /** Pour qui l'on note. Gardé quand le panneau se ferme : il montre encore cette personne en sortant. */
    var notedPersonId by mutableStateOf(panel.value?.personId)
        private set

    val current: Screen get() = stack(tab).last()

    /** Une saisie est peut-être commencée : une feuille est ouverte, ou un écran où l'on écrit. */
    val writing: Boolean
        get() {
            val current = current
            return panel != null || current is Screen.JournalEntry || current is Screen.JournalAdd || (current is Screen.Setting && current.kind.isForm)
        }

    /** Les Réglages sont ouverts : par-dessus l'onglet, sans en faire partie. */
    val inSettings get() = Screen.Settings in stack(tab)

    fun stack(tab: Tab): List<Screen> = stacks.getValue(tab)

    /** Affiche un onglet. Toucher celui déjà affiché ramène à son premier écran, l'usage sur iPhone et Android. */
    fun select(tab: Tab) {
        val stack = stacks.getValue(tab)
        if (tab == this.tab) stack.removeRange(1, stack.size)
        // Les Réglages ne sont pas un écran de l'onglet : partis ailleurs, on ne les retrouve pas en y revenant.
        stack.indexOf(Screen.Settings).takeIf { it > 0 }?.let { stack.removeRange(it, stack.size) }
        this.tab = tab
    }

    /** Affiche Aujourd'hui à son premier écran, même si l'onglet en avait un autre d'ouvert. */
    fun showToday() = show(Tab.Today)

    /** Affiche un onglet à son premier écran, où qu'il en était. */
    fun show(tab: Tab) {
        stacks.getValue(tab).run { removeRange(1, size) }
        this.tab = tab
    }

    /** Le compte a changé de foyer : plus rien de ce qui était ouvert n'existe. */
    fun restart() {
        closePanel()
        Tab.entries.forEach(::show)
        showToday()
    }

    /** Ouvre un écran dans l'onglet affiché. Un détail remplace celui déjà ouvert : choisir une autre ligne n'empile rien. */
    fun open(screen: Screen) {
        val stack = stacks.getValue(tab)
        when {
            // Un double appui n'ouvre pas deux fois le même écran.
            stack.last() == screen -> Unit
            screen.isDetail && !screen.isSubDetail && stack.last().isDetail -> {
                stack.closeDetails()
                stack.add(screen)
            }
            else -> stack.add(screen)
        }
    }

    /** Ouvre la ligne d'une liste : à la place de tout ce qui était ouvert à côté, et jamais par-dessus. */
    fun choose(screen: Screen) {
        val stack = stacks.getValue(tab)
        if (stack.last() == screen) return
        stack.closeDetails()
        stack.add(screen)
    }

    /** Ouvre les Réglages, ou y revient s'ils sont déjà ouverts. */
    fun openSettings() {
        val stack = stacks.getValue(tab)
        if (inSettings) stack.closeDetails() else stack.add(Screen.Settings)
    }

    /** [screen] est le détail de la liste affichée, ouvert par une de ses lignes. */
    fun isChosen(screen: Screen) = stacks.getValue(tab).let { it.getOrNull(it.lastList + 1) == screen }

    /** Ferme les détails ouverts sur la dernière liste. Elle peut elle-même être ouverte par-dessus un détail (les Réglages). */
    private fun SnapshotStateList<Screen>.closeDetails() = removeRange(lastList + 1, size)

    private val List<Screen>.lastList get() = indexOfLast { !it.isDetail }

    /** Ferme [from]. Un double appui n'en ferme pas deux : pendant qu'il sort, l'écran n'est déjà plus le dernier. */
    fun back(from: Screen = current) {
        val stack = stacks.getValue(tab)
        if (stack.size > 1 && stack.last() == from) stack.removeAt(stack.lastIndex)
    }

    fun openPanel(panel: Panel) {
        this.panel = panel
        notedPersonId = panel.personId
    }

    fun closePanel() {
        panel = null
    }
}

/** L'état survit à une rotation, à un pliant qu'on ouvre, et à l'arrêt de l'app en arrière-plan par Android. */
@Composable
internal fun rememberNavigator(): Navigator {
    val tab = rememberSaveable { mutableStateOf(Tab.Today) }
    val panel = rememberSerializable(stateSerializer = Panel.serializer().nullable) { mutableStateOf(null) }
    val stacks = Tab.entries.associateWith { root ->
        key(root) {
            rememberSerializable(serializer = SnapshotStateListSerializer(Screen.serializer())) {
                mutableStateListOf(Screen.Root(root))
            }
        }
    }
    return remember { Navigator(tab, panel, stacks) }
}
