package fr.candelaresi.serelina.ui.stores

import fr.candelaresi.serelina.contract.TodayCardsPreferences
import fr.candelaresi.serelina.ui.showcase.SampleCase
import fr.candelaresi.serelina.ui.showcase.SampleLea
import fr.candelaresi.serelina.ui.showcase.SampleMoment
import fr.candelaresi.serelina.ui.showcase.sampleTimers
import kotlin.time.Instant

/**
 * Les écrans montrés dans les stores, dans l'ordre de la fiche.
 *
 * [caption] : la phrase au-dessus de l'écran, en deux lignes. [alt] : le texte alternatif de Google Play, 140 caractères au plus.
 * [start] : le cas d'exemple. [presses] : les boutons à toucher pour y arriver ;
 * [largePresses] : ensuite, sur une tablette ou un iPhone Duo ouvert, pour remplir le panneau de droite ;
 * [duoPresses] : ensuite, sur un iPhone Duo ouvert seulement.
 */
internal enum class StoreScreen(
    val caption: Words,
    val alt: Words,
    val start: SampleCase = StoreDay,
    val presses: List<Words> = emptyList(),
    val largePresses: List<Words> = emptyList(),
    val duoPresses: List<Words> = emptyList(),
) {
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
            "La feuille Noter : tétée, biberon, couche, sommeil, médicament, température, sortie, temps sur le ventre, lait à congeler.",
            "The Log sheet: breastfeeding, bottle, nappy, sleep, medicine, temperature, outing, tummy time, milk to freeze.",
        ),
        presses = listOf(Words("Noter", "Log")),
    ),
    Household(
        Words("Parents et aidants,\nun seul carnet", "Shared by parents\nand caregivers"),
        Words(
            "L’onglet Foyer : les enfants, les deux parents et un aidant.",
            "The Household tab: the children, both parents and a caregiver.",
        ),
        presses = listOf(Words("Foyer", "Household")),
        largePresses = listOf(Words("Inviter un parent ou un aidant", "Invite a parent or a caregiver")),
    ),
    Night(
        Words("La nuit,\njuste l’essentiel", "At night,\njust the essentials"),
        Words(
            "L’écran de nuit, sombre, avec une tétée en cours et de gros boutons.",
            "The dark night screen, with a breastfeed in progress and large buttons.",
        ),
        SampleCase(SampleMoment.Night, sampleTimers(SampleLea.id, Instant.parse(SampleMoment.Night.time)).take(1)),
    ),
    Journal(
        Words("Retrouver\nchaque journée", "Look back\non any day"),
        Words(
            "L’onglet Journal : les saisies de la journée sur une frise, puis dans une liste.",
            "The Journal tab: the day’s entries on a timeline, then in a list.",
        ),
        presses = listOf(Words("Journal", "Journal")),
        largePresses = listOf(Words("Tétée", "Breastfeed")),
    ),
    Trends(
        Words("Voir le rythme\ns’installer", "See the rhythm\ntake shape"),
        Words(
            "L’onglet Tendances : le sommeil, les repas et les couches, jour par jour.",
            "The Trends tab: sleep, feeds and nappies, day by day.",
        ),
        presses = listOf(Words("Tendances", "Trends"), Words("Plus tard", "Later")),
        // Sans la croissance : en anglais, « 5.2 kg · 57 cm » se coupe sur trois lignes dans une colonne si étroite.
        duoPresses = listOf(Words("Personnaliser", "Customize"), Words("Retirer Croissance", "Remove Growth"), Words("Tendances", "Trends")),
    ),
    Freezer(
        Words("Le lait congelé,\nbien rangé", "Frozen milk,\nall in order"),
        Words(
            "Le congélateur : les poches de lait, la plus urgente d’abord.",
            "The freezer: the milk bags, most urgent first.",
        ),
        presses = listOf(Words("Foyer", "Household"), Words("Congélateur", "Freezer")),
    ),
}

/** Sans la carte « À venir » : la prochaine heure possible d'un médicament se lirait comme un calcul de dose (règle 1.4.2 d'Apple). */
private val StoreDay get() = SampleCase(cards = TodayCardsPreferences(hidden = listOf("upcoming")))
