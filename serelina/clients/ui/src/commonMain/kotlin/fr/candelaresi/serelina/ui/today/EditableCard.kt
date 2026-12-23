package fr.candelaresi.serelina.ui.today

import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.cards_24h_detail
import fr.candelaresi.serelina.ui.resources.cards_last_times_detail
import fr.candelaresi.serelina.ui.resources.cards_night_detail
import fr.candelaresi.serelina.ui.resources.cards_upcoming_detail
import fr.candelaresi.serelina.ui.resources.estimate
import fr.candelaresi.serelina.ui.resources.last_24h
import fr.candelaresi.serelina.ui.resources.last_times
import fr.candelaresi.serelina.ui.resources.next_sleep
import fr.candelaresi.serelina.ui.resources.night_summary
import fr.candelaresi.serelina.ui.resources.upcoming
import org.jetbrains.compose.resources.StringResource

/** Les cartes qu'on range et qu'on masque. Les autres ne viennent que quand elles servent : elles ne se règlent pas. */
internal enum class EditableCard(card: TodayCard, val label: StringResource, val detail: StringResource) {
    NightSummary(TodayCard.NightSummary, Res.string.night_summary, Res.string.cards_night_detail),
    NextSleep(TodayCard.NextSleep, Res.string.next_sleep, Res.string.estimate),
    Last24h(TodayCard.Last24h, Res.string.last_24h, Res.string.cards_24h_detail),
    LastTimes(TodayCard.LastTimes, Res.string.last_times, Res.string.cards_last_times_detail),
    Upcoming(TodayCard.Upcoming, Res.string.upcoming, Res.string.cards_upcoming_detail),
    ;

    val code = card.code

    companion object {
        /** L'ordre choisi, puis celles qui n'y sont pas (une carte plus récente que ce réglage). */
        fun ordered(codes: List<String>): List<EditableCard> =
            (codes.mapNotNull { code -> entries.find { it.code == code } } + entries).distinct()
    }
}
