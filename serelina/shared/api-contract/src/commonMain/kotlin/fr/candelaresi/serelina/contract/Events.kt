package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// Les corps des appels « Saisies et minuteurs » et du temps réel (B-107, docs/v1/api.md).
// Instants en ISO 8601 UTC (`2026-12-20T14:02:00Z`). `details` dépend du type (base-de-donnees.md, « Saisies »).

/**
 * `PUT /v1/households/{householdId}/events/{eventId}` : crée la saisie avec l'identifiant choisi par l'app.
 * `endedAt` absent pour un minuteur qui démarre (types qui durent : `breastfeeding`, `sleep`, `outing`,
 * `tummy_time`, `contraction`) ; sans objet pour une saisie instantanée (sa fin est son début).
 */
@Serializable
data class PutEventRequest(
    val personId: String,
    val type: String,
    val startedAt: String,
    val endedAt: String? = null,
    /** Seulement pour `medication` : la fiche du médicament donné. */
    val medicationId: String? = null,
    val details: JsonObject = JsonObject(emptyMap()),
)

/** `PATCH /v1/households/{householdId}/events/{eventId}` : un champ absent ne change pas ; dans `details`, `null` retire le champ. */
@Serializable
data class PatchEventRequest(
    val startedAt: String? = null,
    /** Donné à un minuteur en cours, l'arrête (comme l'action `stop`). */
    val endedAt: String? = null,
    val details: JsonObject? = null,
)

/** `POST /v1/households/{householdId}/events/{eventId}/timer` : `pause`, `resume`, `switchSide` ou `stop`. */
@Serializable
data class TimerActionRequest(
    val action: String,
    /** Quand l'action a été faite sur le téléphone. Absent : maintenant. */
    val at: String? = null,
    /** Avec `switchSide`, le côté voulu (`left`, `right`) : s'il est déjà en cours, rien ne change. Absent : l'autre côté. */
    val side: String? = null,
)

/**
 * Une saisie. Pour une tétée en cours, `details` porte aussi l'état du minuteur : `currentSide`, `sideSince`
 * (vide en pause), `sides` (secondes déjà comptées de chaque côté) et `pauses` ; l'app en déduit le chrono.
 */
@Serializable
data class EventResponse(
    val id: String,
    val personId: String,
    val type: String,
    val startedAt: String,
    /** Vide : minuteur en cours. */
    val endedAt: String?,
    val medicationId: String?,
    val details: JsonObject,
    /** Le compte qui a fait la saisie (« qui a saisi ») ; vide pour un ancien membre. */
    val enteredBy: String?,
    val createdAt: String,
    val updatedAt: String,
    /** Une prise de médicament (`PUT`, `PATCH`) : l'état de sa fiche après cette prise (B-108). */
    val medication: MedicationResponse? = null,
)
