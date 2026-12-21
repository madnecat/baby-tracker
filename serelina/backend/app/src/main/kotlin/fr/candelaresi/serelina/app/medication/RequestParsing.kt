package fr.candelaresi.serelina.app.medication

import fr.candelaresi.serelina.app.household.notFound
import fr.candelaresi.serelina.app.household.parseUuid
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.domain.MedicationId
import fr.candelaresi.serelina.domain.medication.MedicationForm
import java.math.BigDecimal

// Lire ce que le client envoie aux routes des médicaments (B-108), comme `RequestParsing.kt` des saisies.
// L'identifiant de la fiche dans l'adresse : `404` s'il est mal formé. Le formulaire est vérifié par
// l'objet métier (`Medication`) ; ses refus : `MedicationErrors.kt`.

/** La fiche visée par l'adresse ; `404` si l'identifiant est absent ou mal formé. */
internal fun medicationIdOf(raw: String?): MedicationId = raw?.let(::parseUuid)?.let(::MedicationId) ?: throw notFound()

/** Le formulaire de la fiche (H2.15, H2.16), tel que l'objet métier le reçoit. */
internal fun MedicationRequest.toForm() = MedicationForm(
    name = name,
    doseAmount = doseAmount?.let(BigDecimal::valueOf),
    doseUnit = doseUnit,
    intervalMinutes = intervalMinutes,
    daily = daily,
    maxDosesPer24h = maxDosesPer24h,
)
