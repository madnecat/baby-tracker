package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// `GET /v1/households/{householdId}/persons/{personId}/trends` (B-112, api.md « Tendances et croissance »). Des
// chiffres simples, « comparés à elle-même » : aucune norme, aucun verdict.

@Serializable
data class TrendsResponse(
    val serverNow: String,
    /** `7d`, `30d` ou `3m`. */
    val period: String,
    /** Les jours de la période, du plus ancien à aujourd'hui (en cours). */
    val dates: List<String>,
    /** Les graphiques affichés (ou celui demandé par `chart`), prêts à dessiner. */
    val charts: List<TrendChartResponse>,
    /** Tous les graphiques possibles pour les fonctions activées (Personnaliser, H4.5). */
    val available: List<String>,
    /** La suggestion « Nuit et siestes » (H4.3), une seule fois. */
    val suggestion: SuggestionCard? = null,
)

/**
 * Un graphique : ses séries (une valeur par jour de `dates`, vide = rien à mesurer ce jour-là, et la moyenne par
 * jour sur les jours finis depuis la première saisie) et ses trois chiffres (H4.4). La température n'a pas de
 * séries : ses mesures et les prises des dernières 48 h sont dans `points` et `doses`. `growth` (la carte
 * « Croissance (OMS) », H4.5) n'a ni série ni chiffre : elle garde sa place, ses données viennent de `…/growth`.
 */
@Serializable
data class TrendChartResponse(
    val chart: String,
    val series: List<TrendSeriesResponse>,
    val figures: List<TrendFigureResponse>,
    val points: List<TrendPointResponse> = emptyList(),
    val doses: List<TrendPointResponse> = emptyList(),
)

/** `unit` : `minutes`, `count`, `ml`, `percent` ou `tenthsC`. */
@Serializable
data class TrendSeriesResponse(val key: String, val unit: String, val values: List<Long?>, val average: Double? = null)

@Serializable
data class TrendFigureResponse(val key: String, val unit: String, val value: Double? = null)

/** Une mesure (`value`) ou une prise (`label` : le nom du médicament). */
@Serializable
data class TrendPointResponse(val at: String, val value: Long? = null, val label: String? = null)
