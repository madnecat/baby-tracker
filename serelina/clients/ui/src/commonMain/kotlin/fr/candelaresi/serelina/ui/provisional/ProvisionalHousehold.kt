package fr.candelaresi.serelina.ui.provisional

import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.time.householdToday
import kotlinx.coroutines.flow.filter
import kotlinx.datetime.LocalDate

/**
 * Les personnes que montrent les écrans provisoires : les enfants, puis les parents (l'ordre du menu « Afficher »).
 *
 * [caregiver] : le prénom de l'aidant, quand c'est lui qui est connecté.
 */
internal data class ProvisionalHousehold(
    val children: List<String>,
    val parents: List<String>,
    val caregiver: String? = null,
    val today: LocalDate? = null,
) {
    companion object {
        fun of(me: MeResponse, household: MeHousehold): ProvisionalHousehold {
            val (children, adults) = household.persons.partition { it.kind == "child" }
            return ProvisionalHousehold(
                children.map { it.displayName ?: "À venir" },
                adults.filter { it.accountId != null }.map { it.displayName ?: me.displayName },
                me.displayName.takeIf { household.role == "caregiver" },
                householdToday(household.timezone),
            )
        }
    }
}

/** Celui de la page de démonstration. */
internal val SampleHousehold = ProvisionalHousehold(listOf("Léa", "Tom"), listOf("Thomas", "Maman"))
