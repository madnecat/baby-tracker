package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// Les corps des appels « Congélateur » (B-110, docs/v1/api.md « Congélateur », écrans H2.20, H2.21, H5.9 à H5.12).
// Au niveau du foyer, parents et aidants. Dates en `AAAA-MM-JJ` (jour du fuseau du foyer), instants ISO 8601 UTC,
// quantités en ml.

/** `PUT …/freezer/enabled` (parents) : l'interrupteur « Congélateur » du foyer, dans Foyer → Congélateur. */
@Serializable
data class SetFreezerEnabledRequest(
    val enabled: Boolean,
)

/**
 * `POST …/freezer/bags` (« Congeler une poche »). Seule la quantité est obligatoire : sans [frozenOn], aujourd'hui ;
 * sans [expiresOn], 4 mois après la congélation ; sans [reference], le numéro suivant (`nextReference`).
 */
@Serializable
data class CreateFreezerBagRequest(
    /** De 1 à 500 ml. */
    val quantityMl: Int,
    val frozenOn: String? = null,
    val expiresOn: String? = null,
    /** Le numéro écrit sur la poche : au plus 10 au-dessus du plus grand, jamais celui d'une poche encore congelée. */
    val reference: Int? = null,
    /** Texte libre, donnée de santé : jamais dans les logs. 200 caractères au plus. */
    val notes: String? = null,
)

/**
 * `PATCH …/freezer/bags/{bagId}` (H5.10) : un champ absent ne change pas ; `notes: ""` efface la note. Changer
 * [frozenOn] sans [expiresOn] recalcule la date limite (4 mois), comme la 0.20.
 */
@Serializable
data class UpdateFreezerBagRequest(
    val quantityMl: Int? = null,
    val frozenOn: String? = null,
    val expiresOn: String? = null,
    val reference: Int? = null,
    val notes: String? = null,
)

/** `POST …/freezer/thaw` et `POST …/freezer/unthaw` : les poches, tout ou rien (1 à 50). */
@Serializable
data class FreezerBagIdsRequest(
    val bagIds: List<String> = emptyList(),
)

/** Une poche. */
@Serializable
data class FreezerBagResponse(
    val id: String,
    val reference: Int,
    val quantityMl: Int,
    val frozenOn: String,
    val expiresOn: String,
    /** `frozen` (au congélateur), `used` (décongelée), `expired` (périmée : calculé à la lecture), `discarded` (jetée). */
    val status: String,
    /** Quand elle a été décongelée ou jetée ; absent sinon (et pour une poche périmée). */
    val statusAt: String? = null,
    /** Jours pleins avant la date limite (0 : dernier jour), pour une poche au congélateur seulement. */
    val daysLeft: Int? = null,
    /** Jusqu'à quand « Annuler » (H5.12) marche, pour une poche décongelée depuis moins d'une heure ; absent sinon. */
    val undoableUntil: String? = null,
    val notes: String? = null,
    /** Le compte qui l'a congelée ; absent si ce compte a été supprimé (ou poche reprise de la 0.20 sans auteur). */
    val enteredBy: String? = null,
)

/** Le résumé en haut de la vue Congélateur (H5.9). */
@Serializable
data class FreezerSummary(
    val bagCount: Int,
    val totalMl: Int,
    /** La date limite la plus proche ; absente si le congélateur est vide. */
    val nextExpiresOn: String? = null,
    /** Les poches qui périment dans 7 jours ou moins : la carte « poches qui périment » d'Aujourd'hui. */
    val expiringSoonCount: Int,
)

/** `GET …/freezer` : toute la vue Congélateur en une réponse. */
@Serializable
data class FreezerResponse(
    /** L'interrupteur du foyer. Coupé : la vue se lit encore, mais congeler, modifier, jeter, décongeler répondent `FEATURE_DISABLED`. */
    val enabled: Boolean,
    /** Le jour du foyer, qui sert aux jours restants. */
    val today: String,
    val summary: FreezerSummary,
    /** Les poches au congélateur, de celle qui périme la première à la dernière. */
    val bags: List<FreezerBagResponse>,
    /** L'historique (décongelées, périmées, jetées), la plus récente d'abord, 30 au plus. */
    val history: List<FreezerBagResponse>,
    /** Le numéro de la prochaine poche (pré-rempli dans « Congeler une poche »). */
    val nextReference: Int,
    /** La quantité de la dernière poche congelée (pré-remplie) ; absente si aucune poche. */
    val lastQuantityMl: Int? = null,
)

/** Les poches changées par `thaw` ou `unthaw`. */
@Serializable
data class FreezerBagsResponse(
    val bags: List<FreezerBagResponse>,
)

/** Une option de « Décongeler du lait » (H5.11). */
@Serializable
data class ThawOptionResponse(
    val bags: List<FreezerBagResponse>,
    val totalMl: Int,
    /** Le lait en trop ; négatif quand le stock ne suffit pas (ce qui manque). */
    val overshootMl: Int,
    /** Les poches qui périment dans 3 jours ou moins et que cette option laisse : elles risquent d'être perdues. */
    val leavesUrgent: List<FreezerBagResponse>,
)

/** `GET …/freezer/thaw-plan?targetMl=…` : jusqu'à trois options, la suggérée en premier. */
@Serializable
data class ThawPlanResponse(
    val targetMl: Int,
    /** Faux : le stock n'atteint pas la cible ; la seule option est alors toutes les poches (aucune si vide). */
    val enough: Boolean,
    val options: List<ThawOptionResponse>,
)
