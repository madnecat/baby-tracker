package fr.candelaresi.serelina.ui.journal.entry

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.event.chrono
import fr.candelaresi.serelina.ui.event.consistency
import fr.candelaresi.serelina.ui.event.duration
import fr.candelaresi.serelina.ui.event.volumeMl
import fr.candelaresi.serelina.ui.log.Consistency
import fr.candelaresi.serelina.ui.log.Diaper
import fr.candelaresi.serelina.ui.log.FeedQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

private fun saved(details: String) =
    EventResponse("e", "p", "bottle", "2026-12-20T14:00:00Z", null, null, ApiJson.decodeFromString<JsonObject>(details), null, "2026-12-20T14:00:00Z", "2026-12-20T14:00:00Z")

class EntryEditsTest {
    @Test
    fun seuls_les_champs_changes_partent() {
        val edits = EntryEdits(saved("""{"volumeMl":120,"contents":"formula"}""")).withVolume(150)
        assertEquals(150, edits.shown.volumeMl)
        assertEquals("""{"volumeMl":150}""", edits.toRequest().details.toString())
    }

    @Test
    fun remettre_la_valeur_d_avant_n_est_pas_un_changement() {
        val edits = EntryEdits(saved("""{"volumeMl":120}""")).withVolume(150).withVolume(120).withQuality(FeedQuality.entries.first()).withQuality(null)
        assertFalse(edits.any)
    }

    @Test
    fun une_couche_sans_selles_perd_sa_consistance() {
        val edits = EntryEdits(saved("""{"wet":true,"dirty":true,"consistency":"${Consistency.entries.first().code}"}""")).withDiaper(Diaper.Wet)
        assertNull(edits.shown.consistency)
        assertEquals(JsonNull, edits.toRequest().details!!["consistency"])
    }

    @Test
    fun un_champ_touche_pendant_l_envoi_reste_a_enregistrer() {
        val sent = EntryEdits(saved("""{"volumeMl":120}""")).withVolume(150)
        val later = sent.withQuality(FeedQuality.entries.first()).without(sent.toRequest()).copy(saved = saved("""{"volumeMl":150}"""))
        assertEquals(setOf("quality"), later.toRequest().details!!.keys)
        assertEquals(150, later.shown.volumeMl)
    }

    @Test
    fun les_changements_survivent_a_une_rotation() {
        val event = saved("""{"volumeMl":120}""")
        val edits = EntryEdits.of(event, EntryEdits(event).withVolume(150).toText())
        assertTrue(edits.any)
        assertEquals(150, edits.shown.volumeMl)
    }

    /** De 10 h 00 min 12 s à 10 h 30. */
    private fun feed(end: String? = "2026-12-20T10:30:00Z", details: String = """{"firstSide":"left","sides":{"left":1200,"right":588}}""") =
        saved(details).copy(type = "breastfeeding", startedAt = "2026-12-20T10:00:12Z", endedAt = end)

    private fun EntryEdits.endingAt(time: String) = withHours(slot!!.copy(end = Instant.parse("2026-12-20T$time:00Z")))

    @Test
    fun seule_l_heure_touchee_part_avec_les_autres_changements() {
        val request = EntryEdits(feed()).endingAt("10:40").withQuality(FeedQuality.entries.first()).toRequest()
        assertNull(request.startedAt)
        assertEquals("2026-12-20T10:40:00Z", request.endedAt)
        assertEquals(setOf("quality", "sides"), request.details!!.keys)
    }

    @Test
    fun remettre_l_heure_d_avant_n_est_pas_un_changement() = assertFalse(EntryEdits(feed()).endingAt("10:40").endingAt("10:30").any)

    @Test
    fun la_duree_suit_la_poignee() {
        assertEquals(10.minutes - 12.seconds, EntryEdits(feed()).endingAt("10:10").shown.duration)
        assertEquals(40.minutes - 12.seconds, EntryEdits(feed()).endingAt("10:40").shown.duration)
    }

    @Test
    fun les_heures_envoyees_ne_sont_plus_a_enregistrer_et_celles_touchees_depuis_le_restent() {
        val sent = EntryEdits(feed()).endingAt("10:40")
        val answer = feed(end = "2026-12-20T10:40:00Z")
        assertFalse(sent.without(sent.toRequest()).copy(saved = answer).any)
        assertEquals("2026-12-20T10:45:00Z", sent.endingAt("10:45").without(sent.toRequest()).copy(saved = answer).toRequest().endedAt)
    }

    @Test
    fun les_heures_de_l_autre_parent_l_emportent_si_les_deux_ne_vont_plus_ensemble() {
        val edits = EntryEdits(feed()).let { it.withHours(it.slot!!.copy(start = Instant.parse("2026-12-20T10:20:00Z"))) }
        assertFalse(edits.copy(saved = feed(end = "2026-12-20T10:15:00Z")).any)
    }

    @Test
    fun un_minuteur_compte_depuis_son_nouveau_debut() {
        val running = feed(end = null, details = """{"currentSide":"left","sideSince":"2026-12-20T10:00:12Z"}""")
        val edits = EntryEdits(running).let { it.withHours(it.slot!!.copy(start = Instant.parse("2026-12-20T09:50:00Z"))) }
        assertEquals(30.minutes, edits.shown.chrono.at(Instant.parse("2026-12-20T10:20:00Z")))
        assertNull(edits.toRequest().endedAt)
    }

    @Test
    fun les_heures_survivent_a_une_rotation() {
        val edits = EntryEdits(feed()).endingAt("10:40")
        assertEquals(edits.slot, EntryEdits.of(feed(), edits.toText()).slot)
    }
}
