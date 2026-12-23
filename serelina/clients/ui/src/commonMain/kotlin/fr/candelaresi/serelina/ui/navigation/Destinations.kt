package fr.candelaresi.serelina.ui.navigation

import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_calendar
import fr.candelaresi.serelina.ui.resources.ic_chart_line
import fr.candelaresi.serelina.ui.resources.ic_sun
import fr.candelaresi.serelina.ui.resources.ic_users
import fr.candelaresi.serelina.ui.resources.tab_household
import fr.candelaresi.serelina.ui.resources.tab_journal
import fr.candelaresi.serelina.ui.resources.tab_today
import fr.candelaresi.serelina.ui.resources.tab_trends
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** Les quatre onglets, les mêmes à toutes les tailles. */
internal enum class Tab(val label: StringResource, val icon: DrawableResource) {
    Today(Res.string.tab_today, Res.drawable.ic_sun),
    Journal(Res.string.tab_journal, Res.drawable.ic_calendar),
    Trends(Res.string.tab_trends, Res.drawable.ic_chart_line),
    Household(Res.string.tab_household, Res.drawable.ic_users),
}

/**
 * Un écran de l'app et ses paramètres : l'équivalent d'une route en ASP.NET, mais typée.
 *
 * `@Serializable` : Android peut fermer l'app en arrière-plan, et la rouvre alors sur le même écran.
 */
@Serializable
internal sealed interface Screen {
    /** Le premier écran d'un onglet. */
    @Serializable
    data class Root(val tab: Tab) : Screen

    @Serializable
    data object Settings : Screen

    /** « Modifier les cartes » d'Aujourd'hui. */
    @Serializable
    data object EditCards : Screen

    // Provisoires : les vrais viennent avec C-207 (Journal) et C-209 (Foyer et congélateur).
    @Serializable
    data class JournalEntry(val index: Int) : Screen

    @Serializable
    data class Member(val index: Int) : Screen
}

/** Le détail d'une ligne d'une liste : plein écran sur téléphone, à côté de la liste quand la place le permet. */
internal val Screen.isDetail get() = this is Screen.JournalEntry || this is Screen.Member

/** Un écran dont la liste reste à gauche quand son détail est ouvert. */
internal val Screen.isList get() = this is Screen.Root && (tab == Tab.Journal || tab == Tab.Household)

/**
 * Ce qui s'ouvre par-dessus l'écran ou à côté : une feuille sur téléphone, un panneau à droite ailleurs.
 *
 * C-206 (Saisie) ajoutera ses feuilles ici.
 */
internal enum class Panel {
    /** « Noter » : le choix de ce qu'on note. */
    Log,
    Bottle,

    /** « La naissance » d'un enfant à venir. */
    Birth,

    /** Changer de personne et ouvrir les Réglages, par l'avatar. */
    People,
}
