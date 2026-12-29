package fr.candelaresi.serelina.ui.showcase

import fr.candelaresi.serelina.contract.HouseholdMember
import fr.candelaresi.serelina.contract.MePerson
import kotlinx.datetime.LocalDate

// Les comptes des deux parents, qui signent les saisies du journal.
internal const val FIRST_PARENT = "thomas"
internal const val SECOND_PARENT = "mom"

internal val SampleChildFeatures = listOf("breastfeeding", "bottle", "diapers", "sleep", "outings", "tummy_time", "medication_temperature", "growth")

/**
 * Un foyer d'exemple. Le premier membre est le compte connecté. [invites] : une invitation attend sa réponse.
 * [bagsSince] : le premier lait congelé ; `null` : des poches de tous les âges, même d'avant la naissance.
 */
internal class SampleFamily(
    val persons: List<MePerson>,
    val members: List<HouseholdMember>,
    val invites: Boolean = false,
    val bagsSince: LocalDate? = null,
) {
    val me = members.first().accountId

    /** Le nom de l'aidant. */
    val caregiver = members.first { it.role == "caregiver" }.displayName

    /** Qui a noté, par compte. */
    val authors = members.filter { it.role == "parent" }.associate { it.accountId to it.displayName }
}

internal val SampleLea = MePerson("lea", "child", "Léa", "female", birthDate = "2025-09-14", features = SampleChildFeatures)
internal val SampleTom = MePerson("tom", "child", "Tom", "male", birthDate = "2023-03-02", features = SampleChildFeatures + "night_and_naps")

/** Le foyer de la page de démonstration : tous les cas à la fois, dont un enfant à venir. */
internal val DemoFamily = SampleFamily(
    persons = listOf(
        SampleLea,
        SampleTom,
        MePerson("charlie", "child", "Charlie", "unspecified", birthDate = "2025-10-20", features = SampleChildFeatures),
        MePerson("expected", "child", dueDate = "2026-01-14", features = emptyList()),
        MePerson(FIRST_PARENT, "adult", "Thomas", accountId = FIRST_PARENT, features = listOf("medication_temperature")),
        MePerson(SECOND_PARENT, "adult", "Maman", accountId = SECOND_PARENT, features = listOf("medication_temperature", "contractions")),
    ),
    members = listOf(
        HouseholdMember(FIRST_PARENT, "Thomas", "parent", "2025-09-02T08:00:00Z", 214),
        HouseholdMember(SECOND_PARENT, "Maman", "parent", "2025-09-02T09:00:00Z", 301),
        HouseholdMember("nanny", "Nounou", "caregiver", "2025-10-14T08:00:00Z", 126),
    ),
    invites = true,
)
