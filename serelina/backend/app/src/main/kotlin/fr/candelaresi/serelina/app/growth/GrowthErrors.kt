package fr.candelaresi.serelina.app.growth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.growth.GrowthMeasurement
import fr.candelaresi.serelina.domain.growth.GrowthResult

// Les erreurs des routes de la croissance (B-109 ; docs/v1/api.md, « Codes d'erreur »), comme `MedicationErrors.kt`.
// Le message ne recopie jamais la valeur reçue.

/** La mesure acceptée, ou `400 VALIDATION_FAILED` avec le champ en faute. */
internal fun GrowthResult.orThrow(): GrowthMeasurement = when (this) {
    is GrowthResult.Valid -> measurement
    is GrowthResult.Invalid -> throw ApiException(ErrorCode.VALIDATION_FAILED, problem.message, problem.field)
}

/** « Croissance » est retirée pour cet enfant (`FEATURE_DISABLED`). */
internal fun growthDisabled() = ApiException(ErrorCode.FEATURE_DISABLED, "Growth is turned off for this child")
