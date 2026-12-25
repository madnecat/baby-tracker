package fr.candelaresi.serelina.ui.provisional

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.Last24hCard
import fr.candelaresi.serelina.contract.LastTimesCard
import fr.candelaresi.serelina.contract.NightModeResponse
import fr.candelaresi.serelina.contract.QuickEntryResponse
import fr.candelaresi.serelina.contract.TimelineSegmentResponse
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.time.HouseholdClock
import fr.candelaresi.serelina.ui.today.TodayState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlinx.datetime.TimeZone
import kotlinx.serialization.json.JsonObject

class NightAnytimeTest {
    private val clock = HouseholdClock(TimeZone.UTC)

    private fun event(type: String, at: String) =
        EventResponse(id = type, personId = "p", type = type, startedAt = at, endedAt = at, medicationId = null, details = JsonObject(emptyMap()), enteredBy = null, createdAt = at, updatedAt = at)

    private fun sleep(from: String, to: String) = TimelineSegmentResponse(from, "sleep", from, to)

    private val day = TodayResponse(
        serverNow = "2026-12-25T10:00:00Z",
        personId = "p",
        mode = "day",
        moment = "day",
        cards = emptyList(),
        lastTimes = LastTimesCard(breastfeeding = event("breastfeeding", "2026-12-25T06:00:00Z"), bottle = event("bottle", "2026-12-25T09:00:00Z")),
        last24h = Last24hCard(
            from = "2026-12-24T10:00:00Z",
            segments = listOf(
                sleep("2026-12-24T13:00:00Z", "2026-12-24T14:00:00Z"),
                sleep("2026-12-24T20:00:00Z", "2026-12-25T01:00:00Z"),
                sleep("2026-12-25T02:00:00Z", "2026-12-25T06:00:00Z"),
            ),
            feeds = 2,
            diapers = 0,
            sleepMinutes = 600,
            medications = 0,
            temperatures = 0,
            latest = emptyList(),
        ),
        quickEntry = QuickEntryResponse(types = emptyList(), suggestedSide = "left"),
    )

    @Test
    fun en_plein_jour_le_bloc_de_nuit_vient_de_la_reponse_du_jour() {
        val night = TodayState(day).asAtNight(clock).today!!.night!!
        assertEquals("bottle", night.lastFeed?.type)
        assertEquals("left", night.suggestedSide)
        // La sieste de 13 h ne compte pas.
        assertEquals(9 * 60L, night.tonight?.sleepMinutes)
        assertEquals(1, night.tonight?.wakings)
    }

    @Test
    fun la_vraie_nuit_reste_celle_du_serveur() {
        val state = TodayState(day.copy(night = NightModeResponse(suggestedSide = "right")))
        assertSame(state, state.asAtNight(clock))
    }
}
