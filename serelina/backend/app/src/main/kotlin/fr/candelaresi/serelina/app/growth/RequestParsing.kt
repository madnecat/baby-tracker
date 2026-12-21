package fr.candelaresi.serelina.app.growth

import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.app.person.requiredDateOf
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.domain.GrowthMeasurementId
import fr.candelaresi.serelina.domain.growth.GrowthForm

// Lire ce que le client envoie aux routes de la croissance (B-109), comme `RequestParsing.kt` des médicaments.
// L'identifiant de la mesure dans l'adresse : `404` s'il est mal formé. Le formulaire est vérifié par l'objet
// métier (`GrowthMeasurement`) ; ses refus : `GrowthErrors.kt`.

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
