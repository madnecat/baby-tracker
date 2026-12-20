package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// Les corps des appels « Personnes et fonctions à la carte » (B-106, docs/v1/api.md).
// Dates en `AAAA-MM-JJ` (le jour seul, sans heure, dans le fuseau du foyer). Sexe : `female`, `male` ou
// `unspecified`. Une personne répondue a la forme de [MePerson], fonctions activées comprises.

/**
 * `POST /v1/households/{householdId}/persons` : un enfant (H7.4, H7.4 bis, Foyer → Ajouter un enfant).
 * [birthDate] **ou** [dueDate], jamais les deux. Prénom facultatif seulement « à venir ». Répond `201`.
 */
@Serializable
data class CreateChildRequest(
    val displayName: String? = null,
    val birthDate: String? = null,
    val dueDate: String? = null,
    /** Par défaut `unspecified`. */
    val sex: String = "unspecified",
    /** Les courbes OMS, `female` ou `male`, pour un sexe `unspecified` (H4.7). */
    val growthReference: String? = null,
)

/**
 * `PATCH /v1/households/{householdId}/persons/{personId}` : le profil d'un enfant (H5.3). Un champ absent
 * ne change pas. `displayName: ""` efface le prénom d'un enfant à venir. La naissance d'un enfant à venir
 * passe par `…/birth`. `growthReference` est gardée si le sexe change (demandée une seule fois, H4.7).
 */
@Serializable
data class UpdateChildRequest(
    val displayName: String? = null,
    val birthDate: String? = null,
    val dueDate: String? = null,
    val sex: String? = null,
    val growthReference: String? = null,
)

/** `POST /v1/households/{householdId}/persons/{personId}/birth` : le jour J (H7.10), la date seule. */
@Serializable
data class BirthRequest(
    val birthDate: String = "",
    /** Obligatoire si l'enfant n'a pas encore de prénom. */
    val displayName: String? = null,
    /** Absent : le sexe choisi avant la naissance est gardé. */
    val sex: String? = null,
)

/** `PUT /v1/households/{householdId}/persons/{personId}/features/{feature}` (H6.3, H7.5). */
@Serializable
data class SetFeatureRequest(
    val enabled: Boolean,
)
