package fr.candelaresi.serelina.contract

import kotlinx.serialization.Serializable

// `GET` et `PATCH /v1/households/{householdId}/display-preferences` (B-112) : ce que ce compte affiche, à lui seul.

/** « Modifier les cartes » (H1.10) : `mode` `auto` ou `fixed`, l'ordre fixe et les cartes masquées. */
@Serializable
data class TodayCardsPreferences(
    val mode: String = "auto",
    /** Seulement `nightSummary`, `nextSleep`, `last24h`, `lastTimes`, `upcoming` (les autres ne se masquent pas). */
    val order: List<String> = emptyList(),
    val hidden: List<String> = emptyList(),
)

/** La réponse des deux appels : toutes les préférences. */
@Serializable
data class DisplayPreferencesBody(
    /** La personne affichée (avatar, H1.12) ; absente : le premier enfant. */
    val displayedPersonId: String? = null,
    val todayCards: TodayCardsPreferences = TodayCardsPreferences(),
    /** Les graphiques des Tendances, dans l'ordre (H4.5), `growth` compris ; absent : ceux par défaut (sommeil, nuit et siestes, repas, couches, croissance). */
    val trendCharts: List<String>? = null,
    /** Les suggestions écartées ou acceptées (`night_and_naps`) : elles ne reviennent pas. */
    val dismissedSuggestions: List<String> = emptyList(),
)

/**
 * Le corps du `PATCH` : un champ absent ne change pas. Une app plus ancienne n'efface donc jamais un réglage qu'elle ne
 * connaît pas, et deux écrans qui changent chacun le leur ne s'écrasent pas. Un champ présent remplace le sien en entier.
 */
@Serializable
data class PatchDisplayPreferencesRequest(
    val displayedPersonId: String? = null,
    val todayCards: TodayCardsPreferences? = null,
    val trendCharts: List<String>? = null,
    val dismissedSuggestions: List<String>? = null,
)
