package fr.candelaresi.serelina.ui.stores

import fr.candelaresi.serelina.contract.HouseholdMember
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.showcase.FIRST_PARENT
import fr.candelaresi.serelina.ui.showcase.SECOND_PARENT
import fr.candelaresi.serelina.ui.showcase.SampleCase
import fr.candelaresi.serelina.ui.showcase.SampleChildFeatures
import fr.candelaresi.serelina.ui.showcase.SampleFamily
import fr.candelaresi.serelina.ui.showcase.SampleMoment
import fr.candelaresi.serelina.ui.showcase.sampleTimers
import kotlin.time.Instant

/** Un texte dans les deux langues. C-213 (Langues) ajoutera les autres. */
internal class Words(private val french: String, private val english: String) {
    fun of(language: AppLanguage) = if (language == AppLanguage.French) french else english
}

/**
 * Les écrans montrés dans les stores, dans l'ordre de la fiche.
 *
 * [caption] : la phrase au-dessus de l'écran, en deux lignes. [alt] : le texte alternatif de Google Play, 140 caractères au plus.
 * [start] : le cas d'exemple. [presses] : les boutons à toucher pour y arriver.
 */
internal enum class StoreScreen(val caption: Words, val alt: Words, val start: SampleCase = StoreDay, val presses: List<Words> = emptyList()) {
    Today(
        Words("La journée de bébé\nd’un coup d’œil", "Your baby’s day\nat a glance"),
        Words(
            "L’onglet Aujourd’hui : le prochain sommeil estimé, la frise des dernières 24 heures et les dernières fois.",
            "The Today tab: the estimated next sleep, a timeline of the last 24 hours, and the latest entries.",
        ),
    ),
    Log(
        Words("Tout noter\nau même endroit", "Log everything\nin one place"),
        Words(
            "La feuille Noter : tétée, biberon, couche, sommeil, médicament, température, sortie.",
            "The Log sheet: breastfeeding, bottle, nappy, sleep, medicine, temperature, outing.",
        ),
        presses = listOf(Words("Noter", "Log")),
    ),
    Night(
        Words("La nuit,\njuste l’essentiel", "At night,\njust the essentials"),
        Words(
            "L’écran de nuit, sombre, avec une tétée en cours et de gros boutons.",
            "The dark night screen, with a feeding in progress and large buttons.",
        ),
        SampleCase(SampleMoment.Night, sampleTimers(LEA, Instant.parse(SampleMoment.Night.time)).take(1)),
    ),
    Journal(
        Words("Retrouver\nchaque journée", "Look back\non any day"),
        Words(
            "L’onglet Journal : les saisies de la journée sur une frise, puis dans une liste.",
            "The Journal tab: the day’s entries on a timeline, then in a list.",
        ),
        presses = listOf(Words("Journal", "Journal")),
    ),
    Trends(
        Words("Voir le rythme\ns’installer", "See the rhythm\ntake shape"),
        Words(
            "L’onglet Tendances : le sommeil, les repas et les couches, jour par jour.",
            "The Trends tab: sleep, feeds and nappies, day by day.",
        ),
        presses = listOf(Words("Tendances", "Trends"), Words("Plus tard", "Later")),
    ),
    Household(
        Words("Parents et aidants,\nun seul carnet", "Parents, caregivers,\none journal"),
        Words(
            "L’onglet Foyer : les enfants, les deux parents et un aidant.",
            "The Household tab: the children, both parents and a caregiver.",
        ),
        presses = listOf(Words("Foyer", "Household")),
    ),
    Freezer(
        Words("Le lait congelé,\nbien rangé", "Frozen milk,\nall in order"),
        Words(
            "Le congélateur : les poches de lait, la plus urgente d’abord.",
            "The freezer: the milk bags, most urgent first.",
        ),
        presses = listOf(Words("Foyer", "Household"), Words("Congélateur", "Freezer")),
    ),
    ;

    /** `1-today` : le numéro garde l'ordre de la fiche. */
    val fileName = "${ordinal + 1}-${name.lowercase()}"
}

private const val LEA = "lea"

/** Sans la carte « À venir » : la prochaine heure possible d'un médicament se lirait comme un calcul de dose (règle 1.4.2 d'Apple). */
private val StoreDay get() = SampleCase(cards = TodayCardsPreferences(hidden = listOf("upcoming")))

/** Le foyer des images : inventé, et des prénoms qui vont aux deux langues. */
internal val StoreFamily = SampleFamily(
    persons = listOf(
        MePerson(LEA, "child", "Léa", "female", birthDate = "2025-09-14", features = SampleChildFeatures),
        MePerson("tom", "child", "Tom", "male", birthDate = "2023-03-02", features = SampleChildFeatures + "night_and_naps"),
        MePerson(FIRST_PARENT, "adult", "Alex", accountId = FIRST_PARENT, features = listOf("medication_temperature")),
        MePerson(SECOND_PARENT, "adult", "Camille", accountId = SECOND_PARENT, features = listOf("medication_temperature")),
    ),
    members = listOf(
        HouseholdMember(FIRST_PARENT, "Alex", "parent", "2025-09-02T08:00:00Z", 214),
        HouseholdMember(SECOND_PARENT, "Camille", "parent", "2025-09-02T09:00:00Z", 301),
        HouseholdMember("nanny", "Inès", "caregiver", "2025-10-14T08:00:00Z", 126),
    ),
)
