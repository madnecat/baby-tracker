package fr.candelaresi.serelina.ui.journal.entry

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.event.consistency
import fr.candelaresi.serelina.ui.event.volumeMl
import fr.candelaresi.serelina.ui.log.Consistency
import fr.candelaresi.serelina.ui.log.Diaper
import fr.candelaresi.serelina.ui.log.FeedQuality
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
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
}
