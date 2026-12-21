package fr.candelaresi.serelina.app.growth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.app.person.requiredDateOf
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.domain.GrowthMeasurementId
import fr.candelaresi.serelina.domain.growth.GrowthForm
import fr.candelaresi.serelina.domain.growth.GrowthMeasurement
import fr.candelaresi.serelina.domain.growth.GrowthResult

// Lire ce que le client envoie aux routes de la croissance (B-109), et leurs refus. L'identifiant de la mesure
// dans l'adresse : `404` s'il est mal formé. Le formulaire est vérifié par l'objet métier (`GrowthMeasurement`).
// Le message d'un refus ne recopie jamais la valeur reçue.

/** La mesure visée par l'adresse ; `404` si l'identifiant est absent ou mal formé. */
internal fun measurementIdOf(raw: String?): GrowthMeasurementId =
    raw?.let(::parseUuid)?.let(::GrowthMeasurementId) ?: throw notFound()

/** Le formulaire d'une mesure (H4.6), tel que l'objet métier le reçoit ; `400` si la date est mal formée. */
internal fun GrowthMeasurementRequest.toForm() = GrowthForm(
    measuredOn = requiredDateOf("measuredOn", measuredOn),
    weightG = weightG,
    lengthMm = lengthMm,
    headCircumferenceMm = headCircumferenceMm,
    notes = notes,
)

/** La mesure acceptée, ou `400 VALIDATION_FAILED` avec le champ en faute. */
internal fun GrowthResult.orThrow(): GrowthMeasurement = when (this) {
    is GrowthResult.Valid -> measurement
    is GrowthResult.Invalid -> throw ApiException(ErrorCode.VALIDATION_FAILED, problem.message, problem.field)
}

/** « Croissance » est retirée pour cet enfant (`FEATURE_DISABLED`). */
internal fun growthDisabled() = ApiException(ErrorCode.FEATURE_DISABLED, "Growth is turned off for this child")
