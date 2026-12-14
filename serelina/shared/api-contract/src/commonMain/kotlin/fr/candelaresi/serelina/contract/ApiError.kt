package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

/**
 * Corps de toutes les réponses d'erreur (docs/v1/api.md, « Erreurs »).
 *
 * @property code le code stable, la seule chose que le client interprète.
 * @property message en anglais, pour un développeur, jamais affiché tel quel.
 * @property field le champ en cause, s'il y en a un.
 */
@Serializable
data class ApiError(
    val code: ErrorCode,
    val message: String,
    val field: String? = null,
)
