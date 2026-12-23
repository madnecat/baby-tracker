package fr.candelaresi.serelina.ui.provisional

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.components.TimerKind
import fr.candelaresi.serelina.ui.navigation.MainShell
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.PanelContents
import fr.candelaresi.serelina.ui.navigation.RunningTimer
import fr.candelaresi.serelina.ui.navigation.Screen
import fr.candelaresi.serelina.ui.navigation.Tab
import fr.candelaresi.serelina.ui.navigation.rememberNavigator
import fr.candelaresi.serelina.ui.nochild.NoChildActions
import fr.candelaresi.serelina.ui.nochild.NoChildJournal
import fr.candelaresi.serelina.ui.nochild.NoChildToday
import fr.candelaresi.serelina.ui.nochild.NoChildTrends
import fr.candelaresi.serelina.ui.showcase.BOTTLE
import fr.candelaresi.serelina.ui.showcase.BottleForm
import fr.candelaresi.serelina.ui.showcase.EntryTiles
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import fr.candelaresi.serelina.ui.theme.ThemeMode

/** L'aidant d'exemple, quand la page de démonstration se met à sa place. */
private const val CAREGIVER = "Nounou"

private val Timers = listOf(
    RunningTimer(TimerKind.Feeding, "Tétée · gauche", "18:42"),
    RunningTimer(TimerKind.Outing, "Sortie", "1:04:10"),
)

/** Ce qu'on règle dans les Réglages provisoires pour essayer chaque cas de la navigation. */
internal class DemoSettings(
    val mode: ThemeMode,
    val onMode: (ThemeMode) -> Unit,
    val caregiver: Boolean,
    val onCaregiver: (Boolean) -> Unit,
    val timerCount: Int,
    val onTimerCount: (Int) -> Unit,
    val onQuit: () -> Unit,
)

/**
 * La vraie navigation (paquet `navigation`), remplie d'écrans provisoires et de données d'exemple : une fois connecté,
 * avec les personnes du foyer, ou depuis la page de démonstration.
 *
 * [noChild] : ce que proposent les onglets d'un foyer sans enfant, dont les écrans sont déjà les vrais. [onQuit] : se
 * déconnecter, ou quitter la démonstration.
 *
 * Les cartes C-205 à C-211 remplacent ces écrans un par un ; ce paquet disparaît avec le dernier. Comme pour la page de
 * démonstration, ses textes ne passent pas par les traductions.
 */
@Composable
internal fun ProvisionalMain(
    mode: ThemeMode,
    onMode: (ThemeMode) -> Unit,
    household: ProvisionalHousehold = SampleHousehold,
    noChild: NoChildActions? = null,
    onQuit: () -> Unit,
) {
    val navigator = rememberNavigator()
    val people = household.children + household.parents
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    // Un enfant ajouté prend la place du parent, affiché faute de mieux.
    val person = chosen?.takeIf { it in people } ?: people.firstOrNull().orEmpty()
    // Rejoindre un foyer peut changer de rôle.
    var caregiver by rememberSaveable(household.caregiver) { mutableStateOf(household.caregiver != null) }
    var timerCount by rememberSaveable { mutableIntStateOf(0) }
    val settings = DemoSettings(mode, onMode, caregiver, { caregiver = it }, timerCount, { timerCount = it }, onQuit)
    val timers = Timers.take(timerCount)

    SerelinaTheme(mode) {
        MainShell(
            navigator,
            person = if (caregiver) household.caregiver ?: CAREGIVER else person,
            panels = ProvisionalPanels(navigator, household, person, caregiver, onPerson = { chosen = it }),
            tabs = !caregiver,
            timers = timers,
            onStopTimer = { timerCount-- },
        ) { screen ->
            when (screen) {
                is Screen.Root -> if (household.children.isEmpty() && noChild != null && screen.tab != Tab.Household) {
                    NoChildTab(screen.tab, household, noChild)
                } else when (screen.tab) {
                    Tab.Today -> TodayScreen(person, caregiver, timers)
                    Tab.Journal -> JournalScreen(navigator)
                    Tab.Trends -> TrendsScreen()
                    Tab.Household -> HouseholdScreen(navigator)
                }
                is Screen.JournalEntry -> JournalEntryScreen(screen.index) { navigator.back(screen) }
                is Screen.Member -> MemberScreen(screen.index) { navigator.back(screen) }
                Screen.Settings -> SettingsScreen(settings, navigator)
            }
        }
    }
}

@Composable
private fun NoChildTab(tab: Tab, household: ProvisionalHousehold, actions: NoChildActions) = when (tab) {
    Tab.Today -> household.today?.let { NoChildToday(it, actions) } ?: Unit
    Tab.Journal -> NoChildJournal(actions)
    Tab.Trends -> NoChildTrends(actions)
    Tab.Household -> Unit
}

private class ProvisionalPanels(
    private val navigator: Navigator,
    private val household: ProvisionalHousehold,
    private val person: String,
    private val caregiver: Boolean,
    private val onPerson: (String) -> Unit,
) : PanelContents {
    @Composable
    override fun title(panel: Panel) = when (panel) {
        Panel.Log -> "Noter"
        Panel.Bottle -> BOTTLE
        Panel.People -> "Afficher"
    }

    override fun person(panel: Panel) = person.takeIf { panel == Panel.Bottle }

    @Composable
    override fun ColumnScope.Content(panel: Panel, close: () -> Unit) = when (panel) {
        // Seule la tuile Biberon ouvre sa feuille, les autres ferment : les feuilles viennent avec C-206 (Saisie).
        Panel.Log -> EntryTiles(if (caregiver) household.children else household.children + household.parents) {
            if (it == BOTTLE) navigator.openPanel(Panel.Bottle) else close()
        }
        Panel.Bottle -> BottleForm(close)
        Panel.People -> PeopleMenu(
            household,
            person,
            caregiver,
            onPerson = {
                onPerson(it)
                close()
            },
            onSettings = {
                navigator.open(Screen.Settings)
                close()
            },
        )
    }
}
