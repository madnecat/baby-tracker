package fr.candelaresi.serelina.ui.main

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.child.ChildForm
import fr.candelaresi.serelina.ui.contraction.Contractions
import fr.candelaresi.serelina.ui.freezer.stock.FreezerSession
import fr.candelaresi.serelina.ui.growth.GrowthSession
import fr.candelaresi.serelina.ui.household.HouseholdSession
import fr.candelaresi.serelina.ui.journal.JournalSession
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.nochild.NoChildActions
import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.settings.SettingsSession
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.today.BirthSending
import fr.candelaresi.serelina.ui.today.TodayActions
import fr.candelaresi.serelina.ui.today.TodayState
import fr.candelaresi.serelina.ui.trends.TrendsSession
import fr.candelaresi.serelina.ui.units.Units

/** Ce qu'affichent les onglets, d'où que ça vienne : le serveur, ou la page de démonstration. */
@Immutable
internal class MainData(
    val people: People,
    val person: MePerson,
    val today: TodayState,
    val log: LogSession,
    val journal: JournalSession,
    val contractions: Contractions,
    val trends: TrendsSession,
    /** Pour les feuilles : celle de la personne pour qui l'on note, comme [log]. */
    val growth: GrowthSession,
    val household: HouseholdSession,
    val freezer: FreezerSession,
    val settings: SettingsSession,
    val clock: HouseholdClock,
    val units: Units,
    /** « Modifier les cartes » : `null` tant que le serveur n'a pas répondu. */
    val cards: TodayCardsPreferences? = null,
    val cardsProblem: ApiProblem? = null,
    val birth: BirthSending = BirthSending(),
    /** À dire dès qu'aucune feuille n'est ouverte : un envoi raté après la fermeture de la sienne. */
    val unseen: Panel? = null,
    /**
     * Fait-il nuit au foyer, d'après la dernière plage connue ? Le serveur ne le dit que pour un enfant né. Sert aussi tant
     * qu'Aujourd'hui n'a pas répondu : à 3 h du matin, une seconde d'écran clair éblouit.
     */
    val nightAtHome: Boolean = false,
    /** Dans une version de test : le rendu de nuit à toute heure. */
    val nightTrial: Boolean = false,
) {
    val hasTabs get() = people.caregiver == null

    /** Les couleurs de nuit, dans tous les onglets et pour tout le monde : passer d'un enfant à un parent ne rallume pas l'écran. */
    val night: Boolean get() = nightTrial || if (person.isBorn && today.today != null) today.night else nightAtHome
}

/** Ce que les onglets changent. */
internal class MainActions(
    val today: TodayActions,
    val onPerson: (MePerson) -> Unit,
    val onCards: (TodayCardsPreferences) -> Unit,
    val onRetryCards: () -> Unit,
    val onBirth: (ChildForm, String) -> Unit,
    val noChild: NoChildActions,
    /** Pour partager une invitation, un export. */
    val device: Device,
    val onUnseenShown: () -> Unit = {},
)
