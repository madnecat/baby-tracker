package fr.candelaresi.serelina.ui.navigation

import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.about_licences
import fr.candelaresi.serelina.ui.resources.ic_calendar
import fr.candelaresi.serelina.ui.resources.ic_chart_line
import fr.candelaresi.serelina.ui.resources.ic_sun
import fr.candelaresi.serelina.ui.resources.ic_users
import fr.candelaresi.serelina.ui.resources.settings_about
import fr.candelaresi.serelina.ui.resources.settings_account
import fr.candelaresi.serelina.ui.resources.settings_appearance
import fr.candelaresi.serelina.ui.resources.data_title
import fr.candelaresi.serelina.ui.resources.settings_delete
import fr.candelaresi.serelina.ui.resources.settings_help
import fr.candelaresi.serelina.ui.resources.settings_language
import fr.candelaresi.serelina.ui.resources.settings_night
import fr.candelaresi.serelina.ui.resources.settings_password
import fr.candelaresi.serelina.ui.resources.settings_units
import fr.candelaresi.serelina.ui.resources.tab_household
import fr.candelaresi.serelina.ui.resources.tab_journal
import fr.candelaresi.serelina.ui.resources.tab_today
import fr.candelaresi.serelina.ui.resources.tab_trends
import fr.candelaresi.serelina.ui.trends.TrendKind
import fr.candelaresi.serelina.ui.trends.Trends
import kotlinx.datetime.LocalDate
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

    /** Un réglage : une ligne des Réglages, un écran. */
    @Serializable
    data class Setting(val kind: SettingKind) : Screen

    /** « Modifier les cartes » d'Aujourd'hui. */
    @Serializable
    data object EditCards : Screen

    /** Une saisie. [day] : son jour, quand elle s'ouvre depuis une série de contractions ; `null` pour le jour qu'affiche le Journal. */
    @Serializable
    data class JournalEntry(val eventId: String, val day: LocalDate? = null) : Screen

    /** Ajouter une saisie oubliée à [personId]. [slot] : le créneau dessiné, ou proposé. */
    @Serializable
    data class JournalAdd(val personId: String, val slot: Slot) : Screen

    /** Une série de contractions de [personId]. [seriesId] : `null` pour la plus récente, ouverte depuis Aujourd'hui. */
    @Serializable
    data class Contractions(val personId: String, val seriesId: String? = null) : Screen

    /** Un graphique des Tendances en grand. */
    @Serializable
    data class TrendChart(val kind: TrendKind) : Screen

    /** Les graphiques des Tendances à afficher, et leur ordre. */
    @Serializable
    data object CustomizeTrends : Screen

    /** Les mesures et les courbes de l'OMS. */
    @Serializable
    data object Growth : Screen

    /** Le profil d'un enfant. */
    @Serializable
    data class Child(val personId: String) : Screen

    /** Un membre du foyer. */
    @Serializable
    data class Member(val accountId: String) : Screen

    /** Les fonctions à la carte d'une personne. */
    @Serializable
    data class Features(val personId: String) : Screen

    /** Inviter un parent ou un aidant. */
    @Serializable
    data object Invite : Screen

    /** Le congélateur d'un aidant, qui n'a pas le Foyer. */
    @Serializable
    data object Freezer : Screen
}

internal enum class SettingKind(val title: StringResource) {
    NightRange(Res.string.settings_night),
    Language(Res.string.settings_language),
    Units(Res.string.settings_units),
    Appearance(Res.string.settings_appearance),
    Account(Res.string.settings_account),
    Password(Res.string.settings_password),
    Data(Res.string.data_title),
    Help(Res.string.settings_help),
    About(Res.string.settings_about),
    Licences(Res.string.about_licences),
    DeleteAccount(Res.string.settings_delete),
}

/** On y tape quelque chose, que rien ne doit faire perdre. */
internal val SettingKind.isForm get() = this == SettingKind.Account || this == SettingKind.Password || this == SettingKind.DeleteAccount

/** Le détail d'une ligne d'une liste : plein écran sur téléphone, à côté de la liste quand la place le permet. */
internal val Screen.isDetail
    get() = this is Screen.JournalEntry || this is Screen.TrendChart || this is Screen.Child || this is Screen.Member || this is Screen.Features ||
        this == Screen.Invite || this is Screen.Setting || this is Screen.Contractions && seriesId != null

/** Un détail ouvert depuis un autre : il s'empile dessus, et « Retour » y ramène. */
internal val Screen.isSubDetail get() = this is Screen.Features || this == Screen.Setting(SettingKind.Licences) || this is Screen.JournalEntry && day != null

/** Un écran dont la liste reste à gauche quand son détail est ouvert. */
internal val Screen.isList get() = this is Screen.Root && (tab == Tab.Journal || tab == Tab.Household) || this == Screen.Settings

/** Une liste qui ne reste à côté de son détail qu'en grande largeur : en moyen, les Tendances sont une grille (planche H10.1). */
internal val Screen.isWideList get() = this == Screen.Root(Tab.Trends)
