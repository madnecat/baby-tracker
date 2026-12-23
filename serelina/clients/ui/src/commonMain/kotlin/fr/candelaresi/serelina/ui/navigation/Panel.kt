package fr.candelaresi.serelina.ui.navigation

import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.medication.Dose
import kotlinx.serialization.Serializable

/**
 * Ce qui s'ouvre par-dessus l'écran ou à côté : une feuille sur téléphone, un panneau à droite ailleurs.
 *
 * Avec ses paramètres, comme [Screen]. [personId] : pour qui l'on note, qui n'est pas toujours la personne affichée ;
 * `null` quand cela ne concerne personne en particulier, ou pour la personne affichée.
 */
@Serializable
internal sealed interface Panel {
    val personId: String? get() = null

    /** Deux panneaux de même [place] sont le même contenu, un peu changé : rien ne fond ni ne repart de zéro. */
    val place: String get() = toString()

    /** « Noter » : pour qui, et quoi. */
    @Serializable
    data class Log(override val personId: String? = null) : Panel {
        override val place get() = "Log"
    }

    /** La feuille d'une saisie. */
    @Serializable
    data class Entry(val kind: EventKind, override val personId: String) : Panel

    /** « Tétée enregistrée ». [leftSeconds], [rightSeconds] : le temps donné de chaque côté. */
    @Serializable
    data class FeedEnd(val eventId: String, override val personId: String, val leftSeconds: Long, val rightSeconds: Long) : Panel

    /** La liste des médicaments d'une personne. */
    @Serializable
    data class Medications(override val personId: String) : Panel

    /** Une étape autour d'un médicament. [medicationId] : `null` pour en ajouter un. */
    @Serializable
    data class Medication(val step: MedicationStep, override val personId: String, val medicationId: String? = null) : Panel

    /** « Congeler une poche » : au foyer, et non à une personne. */
    @Serializable
    data object FreezeBag : Panel

    /** La poche vient d'être enregistrée : son numéro, à écrire dessus. */
    @Serializable
    data class BagFrozen(val reference: Int, val quantityMl: Int, val expiresOn: String) : Panel

    /** « La naissance » d'un enfant à venir. */
    @Serializable
    data object Birth : Panel

    /** Changer de personne et ouvrir les Réglages, par l'avatar. */
    @Serializable
    data object People : Panel
}

internal enum class MedicationStep {
    /** Noter une dose, en choisissant sa quantité et son heure. */
    Dose,

    /** « Trop tôt pour une autre dose », ou une dose notée il y a peu. */
    Warning,

    /** Noter quand même une dose, déjà donnée. */
    LateDose,

    /** Ajouter un médicament, ou changer sa fiche. */
    Card,

    /** « Retirer ce médicament ? » */
    Remove,
}
