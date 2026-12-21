package fr.candelaresi.serelina.domain.display

import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.person.Feature
import fr.candelaresi.serelina.domain.today.TodayCard
import fr.candelaresi.serelina.domain.trends.TrendChart

/** « Modifier les cartes » (H1.10) : ordre automatique ou fixe, et les cartes masquées (seulement celles qui se masquent). */
data class TodayCardsPreference(val fixed: Boolean, val order: List<TodayCard>, val hidden: Set<TodayCard>) {
    companion object {
        val AUTOMATIC = TodayCardsPreference(fixed = false, order = emptyList(), hidden = emptySet())
    }
}

/** Les suggestions « une seule fois » (H1.6, H4.3) : une fois écartées (« Plus tard ») ou acceptées, elles ne reviennent pas. */
enum class Suggestion(val code: String) {
    NIGHT_AND_NAPS("night_and_naps"),
    ;

    companion object {
        fun parse(code: String): Suggestion? = entries.firstOrNull { it.code == code }

        /**
         * « Nuit et siestes » (H1.6 sur Aujourd'hui, H4.3 sur les Tendances, la même règle) : une vraie nuit est
         * apparue ([sleepPhase] 2 et plus), la fonction n'est pas encore activée, la suggestion n'a jamais été écartée.
         */
        fun nightAndNapsDue(sleepPhase: Int, features: Collection<Feature>, dismissed: Set<Suggestion>): Boolean =
            sleepPhase >= 2 && nightAndNapsOpen(features, dismissed)

        /** « Nuit et siestes » peut encore être proposée (avant d'estimer le sommeil, qui rejoue trois semaines). */
        fun nightAndNapsOpen(features: Collection<Feature>, dismissed: Set<Suggestion>): Boolean =
            Feature.NIGHT_AND_NAPS !in features && NIGHT_AND_NAPS !in dismissed
    }
}

/**
 * Ce qu'un compte affiche dans un foyer (table `display_preferences`, une ligne par compte et par foyer ; B-112) :
 * la personne affichée, les cartes d'Aujourd'hui, les graphiques des Tendances (`null` : ceux par défaut) et les
 * suggestions écartées. Chaque parent ou aidant a les siennes ; elles ne changent rien aux données.
 */
data class DisplayPreferences(
    val displayedPersonId: PersonId?,
    val todayCards: TodayCardsPreference,
    val trendCharts: List<TrendChart>?,
    val dismissedSuggestions: Set<Suggestion>,
) {
    companion object {
        val DEFAULT = DisplayPreferences(null, TodayCardsPreference.AUTOMATIC, null, emptySet())

        /** Le premier problème de [raw] (champ, message), ou `null` : codes inconnus, carte fixe, doublons. */
        fun problemWith(raw: RawDisplayPreferences): Pair<String, String>? = when {
            raw.todayOrder.any { TodayCard.parse(it)?.hideable != true } -> "todayCards.order" to "unknown or fixed card"
            raw.todayHidden.any { TodayCard.parse(it)?.hideable != true } -> "todayCards.hidden" to "unknown or fixed card"
            raw.todayOrder.toSet().size != raw.todayOrder.size -> "todayCards.order" to "a card is listed twice"
            raw.trendCharts != null && raw.trendCharts.any { TrendChart.parse(it) == null } -> "trendCharts" to "unknown chart"
            raw.trendCharts != null && raw.trendCharts.toSet().size != raw.trendCharts.size -> "trendCharts" to "a chart is listed twice"
            raw.dismissedSuggestions.any { Suggestion.parse(it) == null } -> "dismissedSuggestions" to "unknown suggestion"
            raw.todayMode !in setOf("auto", "fixed") -> "todayCards.mode" to "mode must be auto or fixed"
            else -> null
        }

        /** Les préférences de [raw], déjà vérifiées par [problemWith] (ou relues de la base). */
        fun trusted(raw: RawDisplayPreferences, displayedPersonId: PersonId?): DisplayPreferences = DisplayPreferences(
            displayedPersonId = displayedPersonId,
            todayCards = TodayCardsPreference(
                fixed = raw.todayMode == "fixed",
                order = raw.todayOrder.mapNotNull(TodayCard::parse).filter { it.hideable },
                hidden = raw.todayHidden.mapNotNull(TodayCard::parse).filter { it.hideable }.toSet(),
            ),
            trendCharts = raw.trendCharts?.mapNotNull(TrendChart::parse)?.distinct(),
            dismissedSuggestions = raw.dismissedSuggestions.mapNotNull(Suggestion::parse).toSet(),
        )
    }
}

/** Les préférences telles qu'elles arrivent (de l'API ou de la base), avant vérification. */
data class RawDisplayPreferences(
    val todayMode: String = "auto",
    val todayOrder: List<String> = emptyList(),
    val todayHidden: List<String> = emptyList(),
    val trendCharts: List<String>? = null,
    val dismissedSuggestions: List<String> = emptyList(),
)
