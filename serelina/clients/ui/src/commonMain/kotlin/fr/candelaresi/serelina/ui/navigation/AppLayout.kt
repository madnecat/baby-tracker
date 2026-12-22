package fr.candelaresi.serelina.ui.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.Space

/** Les trois classes de largeur (design/decisions.md) : on ne dessine pas par appareil, mais par largeur. */
internal enum class WindowClass(val margin: Dp) {
    /** Téléphone, pliant fermé : barre d'onglets en bas, saisie dans une feuille. */
    Compact(Space.l),

    /** Pliant ouvert, tablette en portrait : rail à gauche, saisie dans un panneau par-dessus. */
    Medium(Space.xl),

    /** Tablette en paysage, ordinateur : barre latérale, panneau à côté. */
    Large(Space.xxl),
    ;

    companion object {
        fun of(width: Dp) = when {
            width < 600.dp -> Compact
            width <= 840.dp -> Medium
            else -> Large
        }
    }
}

internal val PanelWidth = 400.dp

/** Sous cette largeur, une liste et son détail ne tiennent pas côte à côte. Atteinte dès 600, une fois le rail ôté. */
private val TwoPanesMinWidth = 500.dp

/** Ce qui doit rester à l'écran à côté du panneau : la largeur d'un petit téléphone. */
private val BesidePanelMinWidth = 360.dp

/** Ce qui sert à changer d'onglet. Un aidant n'a rien : [None]. */
internal enum class NavigationKind(val width: Dp = 0.dp) { None, TabBar, Rail(92.dp), Sidebar(264.dp) }

/**
 * La mise en page pour une largeur de fenêtre. Aucun état : la même largeur donne toujours la même réponse.
 *
 * [tabs] : faux pour un aidant, qui n'a ni onglets, ni rail, ni barre latérale (planches H1.11 et H10.10).
 */
internal data class AppLayout(val width: Dp, val tabs: Boolean) {
    val window = WindowClass.of(width)

    val navigation = when {
        !tabs -> NavigationKind.None
        window == WindowClass.Compact -> NavigationKind.TabBar
        window == WindowClass.Medium -> NavigationKind.Rail
        else -> NavigationKind.Sidebar
    }

    /**
     * Le panneau se pose à côté de l'écran, sans l'assombrir. En large seulement, et s'il reste assez de place : entre
     * 840 et 1024, il passe par-dessus, comme en moyen. Les planches ne montrent que 1200 et plus.
     */
    val panelBeside = window == WindowClass.Large && width - navigation.width - PanelWidth >= BesidePanelMinWidth

    /** La liste et le détail côte à côte. [panelWidth] : la place prise en ce moment par le panneau posé à côté. */
    fun twoPanes(panelWidth: Dp) = width - navigation.width - panelWidth >= TwoPanesMinWidth
}
