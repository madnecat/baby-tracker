package fr.candelaresi.serelina.ui.settings

import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.household.HouseholdSession
import fr.candelaresi.serelina.ui.main.People
import fr.candelaresi.serelina.ui.navigation.Navigator
import fr.candelaresi.serelina.ui.platform.Device

/** Ce dont chaque écran des Réglages a besoin. */
internal class SettingsPlace(
    val navigator: Navigator,
    val people: People,
    /** La personne affichée : ses lignes sont en tête. */
    val person: MePerson,
    val household: HouseholdSession,
    val settings: SettingsSession,
    val device: Device,
) {
    val isCaregiver get() = people.caregiver != null
}
