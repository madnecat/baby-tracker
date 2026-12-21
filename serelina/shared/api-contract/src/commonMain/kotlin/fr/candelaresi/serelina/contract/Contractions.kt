package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// La réponse de `GET …/persons/{personId}/contractions` (B-111 ; docs/v1/api.md « Journal », écrans H8.1, H8.4
// à H8.6). Les contractions se notent, s'arrêtent, se corrigent et s'annulent par les routes des saisies (type
// `contraction`, B-107) ; ici, ce que le serveur en calcule. Durées en secondes entières, heures en ISO 8601.
// Totalement neutre : des faits (nombre, écarts, durées), jamais de repère, de seuil ni de consigne.

/** Une contraction, telle que la vue contractions (H8.4) et le graphique de série (H8.5) la dessinent. */
@Serializable
data class ContractionResponse(
    /** L'identifiant de la saisie (pour la corriger ou l'annuler par les routes des saisies). */
    val id: String,
    val startedAt: String,
    /** Absente tant que la contraction est en cours. */
    val endedAt: String? = null,
    /** Absente tant que la contraction est en cours. */
    val durationSeconds: Long? = null,
    /** L'écart depuis le **début** de la précédente de la même série ; absent pour la première d'une série. */
    val gapSeconds: Long? = null,
    /** `mild`, `moderate` ou `strong` ; facultative (H8.3). */
    val intensity: String? = null,
)

/**
 * Des durées résumées : la première et la dernière (« écart 11 → 5 min », H8.5, H8.6), la plus courte et la plus
 * longue (« écart 8 à 20 min », H8.6), la moyenne (H8.4).
 */
@Serializable
data class ContractionSpreadResponse(
    val firstSeconds: Long,
    val lastSeconds: Long,
    val minSeconds: Long,
    val maxSeconds: Long,
    val meanSeconds: Long,
)

/** Les contractions de la série la plus récente commencées dans les dernières [minutes] minutes : « Dernière heure » (H8.1), onglets 1 h / 2 h (H8.4). */
@Serializable
data class ContractionWindowResponse(
    val minutes: Int,
    val count: Int,
    /** Moyenne des écarts début à début ; absente avec moins de deux contractions. */
    val meanGapSeconds: Long? = null,
    /** Moyenne des durées des contractions finies ; absente s'il n'y en a pas. */
    val meanDurationSeconds: Long? = null,
)

/** Une série (C4 : une nouvelle série commence après 1 h sans contraction), une ligne du Journal (H8.6). */
@Serializable
data class ContractionSeriesResponse(
    /** L'identifiant de sa première contraction ; à passer en `?series=` pour l'ouvrir. */
    val id: String,
    val startedAt: String,
    /** La fin de sa dernière contraction ; absente si une contraction est en cours. */
    val endedAt: String? = null,
    /** Une contraction en cours, ou la dernière finie il y a moins d'une heure (« Série en cours »). */
    val ongoing: Boolean,
    val count: Int,
    /** Les écarts début à début ; absents avec une seule contraction. */
    val gaps: ContractionSpreadResponse? = null,
    /** Les durées des contractions finies ; absentes s'il n'y en a pas. */
    val durations: ContractionSpreadResponse? = null,
)

/** Une série ouverte (H8.4, H8.5) : son résumé et toutes ses contractions, de la plus ancienne à la plus récente. */
@Serializable
data class ContractionSeriesDetailResponse(
    val summary: ContractionSeriesResponse,
    val contractions: List<ContractionResponse>,
)

/** `GET …/persons/{personId}/contractions` : tout ce que montrent H8.1 et H8.4 à H8.6, en une réponse. */
@Serializable
data class ContractionsResponse(
    /** L'heure du serveur, pour « il y a 4 min » et le chrono d'une contraction en cours. */
    val serverNow: String,
    /** La carte « Dernière heure » (H8.1) et l'onglet « 1 h » (H8.4). */
    val lastHour: ContractionWindowResponse,
    /** L'onglet « 2 h » (H8.4). */
    val lastTwoHours: ContractionWindowResponse,
    /** La dernière contraction (« Dernière il y a 4 min · 1 min 03 · forte », H8.1) ; absente s'il n'y en a aucune. */
    val last: ContractionResponse? = null,
    /** Toutes les séries, de la plus récente à la plus ancienne (Journal, H8.6). */
    val series: List<ContractionSeriesResponse>,
    /** La série demandée par `?series=`, sinon la plus récente ; absente s'il n'y a aucune contraction. */
    val selected: ContractionSeriesDetailResponse? = null,
)
