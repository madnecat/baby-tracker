package fr.candelaresi.serelina.app.medication

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.medication.Medication
import fr.candelaresi.serelina.domain.medication.MedicationResult

// Les erreurs des routes des médicaments (B-108 ; docs/v1/api.md, « Codes d'erreur »), comme `EventErrors.kt`.
// Le message ne recopie jamais la valeur reçue.

/** La fiche acceptée, ou `400 VALIDATION_FAILED` avec le champ en faute. */
internal fun MedicationResult.orThrow(): Medication = when (this) {
    is MedicationResult.Valid -> medication
    is MedicationResult.Invalid -> throw ApiException(ErrorCode.VALIDATION_FAILED, problem.message, problem.field)
}

/** « Médicaments et température » est retirée pour cette personne (`FEATURE_DISABLED`). */
internal fun medicationAlreadyExists() =
    ApiException(ErrorCode.MEDICATION_ALREADY_EXISTS, "This person already has this medication: edit it instead")

internal fun medicationsDisabled() = ApiException(ErrorCode.FEATURE_DISABLED, "Medications are turned off for this person")
