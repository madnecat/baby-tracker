package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// L'export du foyer (B-113, docs/v1/api.md « Export », H6.8, H6.11) : le fichier de
// `GET /v1/households/{householdId}/export?format=json`. Mêmes formats que le reste de l'API : instants en
// ISO 8601 UTC, dates `AAAA-MM-JJ`, unités métriques. Le CSV contient les mêmes données, un tableau par fichier.

@Serializable
data class HouseholdExport(
    /** La version de ce format : elle monte si un champ change de sens. */
    val formatVersion: Int = 1,
    val exportedAt: String,
    /** Le compte qui exporte (l'adresse des autres membres n'est pas dans le fichier). */
    val account: ExportedAccount,
    val household: ExportedHousehold,
    val members: List<HouseholdMember>,
    val persons: List<MePerson>,
    /** Toutes les saisies, y compris celles d'une fonction désactivée. */
    val events: List<EventResponse>,
    /** Toutes les fiches, y compris retirées. */
    val medications: List<ExportedMedication>,
    val growthMeasurements: List<ExportedGrowthMeasurement>,
    /** Toutes les poches : au congélateur, décongelées, périmées, jetées. */
    val freezerBags: List<ExportedFreezerBag>,
)

@Serializable
data class ExportedAccount(
    val id: String,
    val displayName: String,
    val email: String,
    val language: String,
    val units: String,
    val theme: String? = null,
    val healthConsentAt: String? = null,
    /** La version des textes acceptés ; vide pour un compte d'avant la 0.38.0 ou repris de la 0.20. */
    val consentVersion: String? = null,
)

@Serializable
data class ExportedHousehold(
    val id: String,
    val timezone: String,
    val nightStart: String,
    val nightEnd: String,
)

@Serializable
data class ExportedMedication(
    val id: String,
    val personId: String,
    val name: String,
    val presetKey: String? = null,
    val doseAmount: Double? = null,
    val doseUnit: String? = null,
    val intervalMinutes: Int? = null,
    val daily: Boolean,
    val maxDosesPer24h: Int? = null,
    /** Retirée de la liste (H2.17) ; ses prises restent. */
    val archived: Boolean,
)

@Serializable
data class ExportedGrowthMeasurement(
    val id: String,
    val personId: String,
    val measuredOn: String,
    val weightG: Int? = null,
    val lengthMm: Int? = null,
    val headCircumferenceMm: Int? = null,
    val notes: String? = null,
    val enteredBy: String? = null,
)

@Serializable
data class ExportedFreezerBag(
    val id: String,
    val reference: Int,
    val quantityMl: Int,
    val frozenOn: String,
    val expiresOn: String,
    /** `frozen`, `used`, `expired` ou `discarded`, au jour de l'export. */
    val status: String,
    val statusAt: String? = null,
    val notes: String? = null,
    val enteredBy: String? = null,
)
