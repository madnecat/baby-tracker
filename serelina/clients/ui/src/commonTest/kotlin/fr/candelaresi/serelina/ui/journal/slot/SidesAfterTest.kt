package fr.candelaresi.serelina.ui.journal.slot

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.journal.lane.Slot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject

private fun at(time: String) = Instant.parse("2026-12-20T$time:00Z")

/** De 10 h à 10 h 30. */
private fun feed(details: String) =
    EventResponse("e", "p", "breastfeeding", "${at("10:00")}", "${at("10:30")}", null, ApiJson.decodeFromString<JsonObject>(details), null, "${at("10:30")}", "${at("10:30")}")

private const val BOTH = """"firstSide":"right","sides":{"left":600,"right":900}"""

class SidesAfterTest {
    private fun EventResponse.after(from: String, to: String) = sidesAfter(Slot(EventKind.Breastfeeding, at(from), at(to)))?.toString()

    @Test
    fun un_seul_cote_suit_la_duree() {
        assertEquals("""{"sides":{"left":2700,"right":0}}""", feed("""{"firstSide":"left","sides":{"left":1800,"right":0}}""").after("09:45", "10:30"))
    }

    @Test
    fun allongee_au_debut_elle_l_est_sur_le_premier_cote_et_a_la_fin_sur_le_dernier() {
        assertEquals("""{"sides":{"left":600,"right":1200}}""", feed("{$BOTH}").after("09:55", "10:30"))
        assertEquals("""{"sides":{"left":900,"right":900}}""", feed("{$BOTH}").after("10:00", "10:35"))
    }

    @Test
    fun rien_a_envoyer_raccourcie_deplacee_ou_sans_repartition() {
        assertNull(feed("{$BOTH}").after("10:00", "10:20"))
        assertNull(feed("{$BOTH}").after("09:00", "09:30"))
        assertNull(feed("""{"firstSide":"left"}""").after("10:00", "11:00"))
    }
}
