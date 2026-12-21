package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// Les corps des appels « Médicaments » (B-108, docs/v1/api.md). Doses en nombre décimal (`2.5`) ; unité en
// texte court : l'app envoie `ml`, `mg`, `g`, `drop` ou `tablet` pour les unités qu'elle propose (et les
// traduit), une fiche reprise de la 0.20 peut en avoir une autre, affichée telle quelle.

/** Un préréglage (`GET /v1/medication-presets`) : l'app pré-remplit la fiche avec, tout reste modifiable. */
@Serializable
data class MedicationPresetResponse(
    /** `paracetamol`, `ibuprofen`, `vitamin_d`, `iron` : l'app affiche le nom traduit d'après cette clé. */
    val key: String,
    /** `child` ou `adult` : un enfant n'a que les préréglages d'enfant (sans dose : elle dépend de son poids). */
    val personKind: String,
    val doseAmount: Double? = null,
    val doseUnit: String? = null,
    val intervalMinutes: Int? = null,
    val daily: Boolean,
    val maxDosesPer24h: Int? = null,
)

/**
 * `POST …/persons/{personId}/medications` (H2.15) et `PUT /v1/households/{householdId}/medications/{medicationId}`
 * (H2.16, le formulaire complet ; `presetKey` y est ignoré). Règle : `intervalMinutes`, **ou** `daily`, **ou**
 * ni l'un ni l'autre (« à la demande ») ; `maxDosesPer24h` absent = sans maximum.
 */
@Serializable
data class MedicationRequest(
    /** Un préréglage de la sorte de la personne ; absent pour « Autre… ». */
    val presetKey: String? = null,
    /** Le nom tapé pour « Autre… » ; ignoré avec un préréglage. */
    val name: String? = null,
    val doseAmount: Double? = null,
    val doseUnit: String? = null,
    val intervalMinutes: Int? = null,
    val daily: Boolean = false,
    val maxDosesPer24h: Int? = null,
)

/** Où en est le médicament (H2.13) : calculé à partir des heures réelles des prises. Repère, jamais un refus. */
@Serializable
data class MedicationStateResponse(
    val canGiveNow: Boolean,
    /** Quand une dose redevient possible (peut être passé : « possible depuis 14:00 ») ; absent si rien ne l'attend. */
    val nextPossibleAt: String? = null,
    val dosesLast24h: Int,
    /** Seulement pour une prise par jour. */
    val givenToday: Boolean? = null,
    val lastGivenAt: String? = null,
    /**
     * Les heures des prises des dernières 24 h, de la plus récente à la plus ancienne : l'app recalcule tout de
     * suite l'aperçu « prochaine dose » d'une feuille (H2.14 « −10 min », H2.16), maximum sur 24 h compris.
     */
    val recentDoseTimes: List<String> = emptyList(),
)

/** Une fiche active et son état. */
@Serializable
data class MedicationResponse(
    val id: String,
    val personId: String,
    /** Le nom stocké : pour un préréglage, son nom anglais (l'app traduit d'après `presetKey`). */
    val name: String,
    val presetKey: String? = null,
    val doseAmount: Double? = null,
    val doseUnit: String? = null,
    val intervalMinutes: Int? = null,
    val daily: Boolean,
    val maxDosesPer24h: Int? = null,
    val state: MedicationStateResponse,
)
