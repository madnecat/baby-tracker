package fr.candelaresi.serelina.ui.event

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject

private val now = Instant.parse("2026-12-20T14:10:00Z")

private fun event(type: String, details: String, endedAt: String? = null) = EventResponse(
    "e", "p", type, "2026-12-20T14:00:00Z", endedAt, null, ApiJson.decodeFromString<JsonObject>(details), null, "2026-12-20T14:00:00Z", "2026-12-20T14:00:00Z",
)

class EventDetailsTest {
    @Test
    fun une_tetee_en_cours_compte_le_cote_qui_tourne() {
        val feed = event("breastfeeding", """{"currentSide":"right","sideSince":"2026-12-20T14:08:00Z","sides":{"left":300,"right":30},"pauses":[]}""")
        assertFalse(feed.paused)
        assertEquals(Side.Right, feed.currentSide)
        assertEquals(5.minutes, feed.timeOn(Side.Left, now))
        assertEquals(2.minutes + 30.seconds, feed.timeOn(Side.Right, now))
        assertEquals(7.minutes + 30.seconds, feed.chrono.at(now))
    }

    @Test
    fun une_tetee_en_pause_ne_compte_plus() {
        val feed = event(
            "breastfeeding",
            """{"currentSide":"left","sideSince":null,"sides":{"left":300,"right":0},"pauses":[{"from":"2026-12-20T14:05:00Z","to":null}]}""",
        )
        assertTrue(feed.paused)
        assertEquals(Instant.parse("2026-12-20T14:05:00Z"), feed.pausedSince)
        assertEquals(5.minutes, feed.chrono.at(now))
        assertNull(feed.chrono.since)
    }

    @Test
    fun une_tetee_finie_dure_sans_ses_pauses_et_sans_repartition_garde_sa_duree() {
        val end = "2026-12-20T14:20:00Z"
        assertEquals(12.minutes, event("breastfeeding", """{"sides":{"left":720,"right":0}}""", end).duration)
        assertEquals(listOf(Side.Left), event("breastfeeding", """{"sides":{"left":720,"right":0}}""", end).sidesGiven)
        assertEquals(20.minutes, event("breastfeeding", "{}", end).duration)
    }

    @Test
    fun un_champ_inconnu_ou_mal_forme_vaut_absent() {
        val bottle = event("bottle", """{"volumeMl":"beaucoup","content":null}""")
        assertNull(bottle.volumeMl)
        assertNull(event("nouveau", "{}").kind)
        assertFalse(event("sleep", "{}").paused)
    }
}
