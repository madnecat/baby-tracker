package fr.candelaresi.serelina.ui.navigation

import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.components.Card
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.units.Dose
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

    /** Une étape autour d'un médicament. [medicationId] : `null` pour en ajouter un. [dose] : celle déjà réglée, si elle l'est. */
    @Serializable
    data class Medication(val step: MedicationStep, override val personId: String, val medicationId: String? = null, val dose: Dose? = null) : Panel

    /** « Congeler une poche » : au foyer, et non à une personne. */
    @Serializable
    data object FreezeBag : Panel

    /** La poche vient d'être enregistrée : son numéro, à écrire dessus. */
    @Serializable
    data class BagFrozen(val reference: Int, val quantityMl: Int, val expiresOn: String) : Panel

    /** « Décongeler du lait » : quelles poches sortir pour un biberon. */
    @Serializable
    data object Thaw : Panel

    /** « Décongelées » : les poches à sortir. [bagIds] : pour « Annuler ». */
    @Serializable
    data class Thawed(val bagIds: List<String>, val references: List<Int>) : Panel

    /** Une poche du congélateur. */
    @Serializable
    data class Bag(val bagId: String) : Panel

    /** « Jeter la poche ? » */
    @Serializable
    data class DiscardBag(val bagId: String) : Panel

    /** Le prénom d'un enfant. [childId], et non [personId] : on ne note rien pour lui. */
    @Serializable
    data class ChildName(val childId: String) : Panel

    /** Sa date de naissance, ou sa date prévue. */
    @Serializable
    data class ChildDate(val childId: String) : Panel

    /** « Supprimer le profil ? », ou le retirer s'il est à venir. */
    @Serializable
    data class RemoveChild(val childId: String) : Panel

    /** « Retirer du foyer ? », ou « Quitter le foyer ? ». */
    @Serializable
    data class RemoveMember(val accountId: String) : Panel

    /** Un envoi a échoué alors que sa feuille [form] était déjà fermée. [unsure] : sans réponse, il a pu passer quand même. */
    @Serializable
    data class NotSaved(val form: Panel, val unsure: Boolean) : Panel {
        override val personId get() = form.personId
    }

    /** Le fuseau du foyer. */
    @Serializable
    data object TimeZone : Panel

    /** Exporter le foyer. [then] : la feuille d'où l'on vient (« Exporter d'abord »), où revenir ensuite. */
    @Serializable
    data class Export(val then: Panel? = null) : Panel

    /** Le consentement aux données de santé. */
    @Serializable
    data object HealthConsent : Panel

    /** L'envoi d'un réglage a échoué, une fois son écran quitté. */
    @Serializable
    data class SettingNotSaved(val setting: UnsavedSetting) : Panel

    /** « Supprimer cette saisie ? », depuis le Journal. */
    @Serializable
    data class RemoveEntry(val eventId: String, override val personId: String) : Panel

    /** Une mesure de croissance. [measurementId] : `null` pour en ajouter une. */
    @Serializable
    data class Measure(override val personId: String, val measurementId: String? = null) : Panel

    /** « Supprimer la mesure ? » */
    @Serializable
    data class RemoveMeasure(override val personId: String, val measurementId: String) : Panel

    /** « Quelle référence ? », pour les courbes d'un enfant dont le sexe n'est pas précisé. */
    @Serializable
    data class GrowthReference(override val personId: String) : Panel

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

    /** « Plus tôt que prévu sur la fiche », ou une dose notée il y a peu. */
    Warning,

    /** Noter quand même une dose, déjà donnée. */
    LateDose,

    /** Ajouter un médicament, ou changer sa fiche. */
    Card,

    /** « Retirer ce médicament ? » */
    Remove,
}

/** Ce qu'il faut dire d'un envoi fini sans sa feuille ; `null` : il a réussi. */
internal fun notSaved(form: Panel, result: ApiResult<*>): Panel? = result.problem?.let { Panel.NotSaved(form, unsure = it == ApiProblem.Unreachable) }

internal enum class UnsavedSetting { NightRange, TimeZone, Name }
