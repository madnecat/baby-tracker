package fr.candelaresi.serelina.ui.today

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.LastTimesCard
import fr.candelaresi.serelina.contract.TodayResponse

/**
 * Les cartes d'Aujourd'hui. [code] : leur nom dans `TodayResponse.cards`, qui donne leur ordre. Une carte que cette
 * version de l'app ne connaît pas est simplement sautée. « Sans enfant » (`noChild`) est un écran entier, pas une carte.
 */
internal enum class TodayCard(val code: String, val isIn: (TodayResponse) -> Boolean) {
    Timers("timers", { !it.timers.isNullOrEmpty() }),
    Temperature("fever", { it.fever != null }),
    Birth("birth", { it.birth != null }),
    FirstDay("firstDay", { true }),
    Suggestion("suggestion", { it.suggestion?.key == NIGHT_AND_NAPS }),
    NightSummary("nightSummary", { it.nightSummary != null }),
    NextSleep("nextSleep", { it.nextSleep != null }),
    Contractions("contractionsLastHour", { it.contractionsLastHour != null }),
    Medications("medications", { !it.medications.isNullOrEmpty() }),
    FreezerExpiring("freezerExpiring", { !it.freezerExpiring.isNullOrEmpty() }),
    Freezer("freezer", { it.freezer != null }),
    Last24h("last24h", { it.last24h != null }),
    LastTimes("lastTimes", { it.lastTimes?.isEmpty == false }),
    Upcoming("upcoming", { !it.upcoming.isNullOrEmpty() }),
    ;

    companion object {
        /** Celles à montrer, dans l'ordre du serveur. */
        fun shownIn(today: TodayResponse): List<TodayCard> =
            today.cards.mapNotNull { code -> entries.find { it.code == code } }.distinct().filter { it.isIn(today) }
    }
}

private val LastTimesCard.isEmpty
    get() = breastfeeding == null && bottle == null && diaper == null && wokeAt == null && medicationsDue.isEmpty()

/**
 * Une carte affichée, avec la réponse où elle était pour la dernière fois. [entering] : elle vient d'arriver sur un écran
 * déjà ouvert. [visible] : faux pendant qu'elle s'en va.
 */
@Immutable
internal data class ShownCard(val card: TodayCard, val today: TodayResponse, val entering: Boolean = false, val visible: Boolean = true)

/**
 * Les cartes de [today], et celles d'avant qui n'y sont plus : elles restent à leur place le temps de se refermer. Rien
 * ne disparaît d'un coup sous le doigt.
 */
internal fun List<ShownCard>.updatedWith(today: TodayResponse): List<ShownCard> {
    val shown = TodayCard.shownIn(today).map { card -> ShownCard(card, today, entering = isNotEmpty() && none { it.visible && it.card == card }) }.toMutableList()
    forEachIndexed { index, old ->
        if (old.visible && shown.none { it.card == old.card }) shown.add(index.coerceAtMost(shown.size), old.copy(visible = false))
    }
    return shown
}
