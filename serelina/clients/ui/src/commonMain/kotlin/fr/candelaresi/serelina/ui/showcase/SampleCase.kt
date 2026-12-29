package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.Immutable
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.TodayCardsPreferences

/** Un moment des planches : le 2 décembre 2025, un mardi, à cette heure-là. [time] : en UTC. */
internal enum class SampleMoment(val label: String, val time: String) {
    Day("Jour", "2025-12-02T13:05:00Z"),
    Morning("Matin", "2025-12-02T06:40:00Z"),
    Night("3 h du matin", "2025-12-02T02:12:00Z"),
}

/** Ce que contiennent les réponses d'exemple. [timers] : ceux qui tournent. */
@Immutable
internal data class SampleCase(
    val moment: SampleMoment = SampleMoment.Day,
    val timers: List<EventResponse> = emptyList(),
    val fever: Boolean = false,
    val caregiver: Boolean = false,
    val emptyFreezer: Boolean = false,
    val cards: TodayCardsPreferences = TodayCardsPreferences(),
)
