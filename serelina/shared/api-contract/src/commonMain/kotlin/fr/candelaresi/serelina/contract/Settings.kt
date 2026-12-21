package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// Les corps des Réglages (B-113, docs/v1/api.md « Compte et connexion » et « Foyer », écrans H6.4 à H6.11).

/** `PATCH /v1/me` : un champ absent ne change pas. Répond [MeResponse]. */
@Serializable
data class UpdateMeRequest(
    /** Le prénom du compte ; la fiche adulte du parent le suit. */
    val displayName: String? = null,
    /** `fr` ou `en`. */
    val language: String? = null,
    /** `metric` ou `imperial` : l'affichage seulement, le serveur reste en métrique. */
    val units: String? = null,
    /** `light`, `dark` ou `auto` (suivre le téléphone ; `theme` est alors absent de [MeResponse]). */
    val theme: String? = null,
)

/** `POST /v1/me/delete` : le mot de passe pour confirmer (H6.11). Immédiat et définitif. Répond `204`. */
@Serializable
data class DeleteAccountRequest(
    val password: String = "",
)

/** `PATCH /v1/households/{householdId}` (parents) : un champ absent ne change pas. Répond [HouseholdResponse]. */
@Serializable
data class UpdateHouseholdRequest(
    /** Le fuseau IANA (ex. `Europe/Paris`) ; il s'applique à toutes les données, anciennes comprises. */
    val timezone: String? = null,
    /** La plage de nuit (H6.4), `HH:MM` au pas de 30 minutes ; le début et la fin diffèrent. */
    val nightStart: String? = null,
    val nightEnd: String? = null,
)
