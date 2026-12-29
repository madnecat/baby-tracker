package fr.candelaresi.serelina.ui.stores

import fr.candelaresi.serelina.contract.HouseholdMember
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.ui.showcase.FIRST_PARENT
import fr.candelaresi.serelina.ui.showcase.SECOND_PARENT
import fr.candelaresi.serelina.ui.showcase.SampleFamily
import fr.candelaresi.serelina.ui.showcase.SampleLea
import fr.candelaresi.serelina.ui.showcase.SampleTom
import kotlinx.datetime.LocalDate

/** Le foyer des images : inventé, avec des prénoms qui vont aux deux langues, et du lait congelé depuis la naissance de Léa. */
internal val StoreFamily = SampleFamily(
    persons = listOf(
        SampleLea,
        SampleTom,
        MePerson(FIRST_PARENT, "adult", "Alex", accountId = FIRST_PARENT, features = listOf("medication_temperature")),
        MePerson(SECOND_PARENT, "adult", "Camille", accountId = SECOND_PARENT, features = listOf("medication_temperature")),
    ),
    members = listOf(
        HouseholdMember(FIRST_PARENT, "Alex", "parent", "2025-09-02T08:00:00Z", 214),
        HouseholdMember(SECOND_PARENT, "Camille", "parent", "2025-09-02T09:00:00Z", 301),
        HouseholdMember("nanny", "Inès", "caregiver", "2025-10-14T08:00:00Z", 126),
    ),
    bagsSince = LocalDate.parse(SampleLea.birthDate!!),
)
