package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// Les corps des appels « Croissance » (B-109, docs/v1/api.md « Tendances et croissance », écrans H4.6, H4.7).
// Unités entières : grammes et millimètres (l'app affiche kg et cm, ou les unités impériales). Dates en
// `AAAA-MM-JJ`, le jour seul.

/**
 * `POST …/persons/{personId}/growth` (« + mesure ») et `PUT …/persons/{personId}/growth/{measurementId}`
 * (corriger : le formulaire complet, un champ absent est vidé ; une feuille qui ne montre pas `notes` la renvoie
 * telle quelle, sinon elle serait effacée). Au moins une des trois valeurs.
 */
@Serializable
data class GrowthMeasurementRequest(
    val measuredOn: String,
    val weightG: Int? = null,
    val lengthMm: Int? = null,
    val headCircumferenceMm: Int? = null,
    /** Texte libre, donnée de santé : jamais dans les logs. 500 caractères au plus. */
    val notes: String? = null,
)

/** Une mesure. */
@Serializable
data class GrowthMeasurementResponse(
    val id: String,
    val personId: String,
    val measuredOn: String,
    /**
     * L'âge de l'enfant ce jour-là, en jours (0 au plus tôt). Sur l'axe des courbes, en mois :
     * `ageDays / 30.4375` (le mois moyen des tables de l'OMS).
     */
    val ageDays: Int,
    val weightG: Int? = null,
    val lengthMm: Int? = null,
    val headCircumferenceMm: Int? = null,
    val notes: String? = null,
    /** Le compte qui l'a saisie ; absent si ce compte a été supprimé (ou mesure reprise de la 0.20 sans auteur). */
    val enteredBy: String? = null,
)

/** Un point d'une courbe OMS : à [ageMonths] mois, la valeur (g ou mm) de chaque centile de [GrowthResponse.percentiles]. */
@Serializable
data class GrowthCurvePoint(
    val ageMonths: Int,
    val values: List<Int>,
)

/** Les courbes OMS d'un enfant, une par onglet de H4.6 (la taille s'arrête à 24 mois, comme les tables de l'OMS). */
@Serializable
data class GrowthCurvesResponse(
    val weight: List<GrowthCurvePoint>,
    val length: List<GrowthCurvePoint>,
    val headCircumference: List<GrowthCurvePoint>,
)

/**
 * `GET …/persons/{personId}/growth` (H4.6) : les mesures (de la plus ancienne à la plus récente) et les courbes
 * OMS de la naissance à l'âge de l'enfant plus un mois. Jamais de centile d'une mesure ni de verdict.
 */
@Serializable
data class GrowthResponse(
    /** Absente pour un enfant à venir : ni mesure ni courbe. */
    val birthDate: String? = null,
    /**
     * `female` ou `male` : le sexe de l'enfant, ou la référence choisie s'il est « non précisé ». Absente : pas
     * encore choisie, l'app la demande (H4.7, `PATCH …/persons/{personId}` avec `growthReference`) ; pas de courbes.
     */
    val reference: String? = null,
    /** Les centiles tracés, dans l'ordre des valeurs de chaque point : 3, 15, 50, 85, 97. */
    val percentiles: List<Int>,
    val curves: GrowthCurvesResponse? = null,
    val measurements: List<GrowthMeasurementResponse>,
)
