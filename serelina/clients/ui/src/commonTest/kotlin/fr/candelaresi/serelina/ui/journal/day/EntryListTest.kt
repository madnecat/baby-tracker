package fr.candelaresi.serelina.ui.journal.day

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.JournalEntryResponse
import fr.candelaresi.serelina.contract.JournalLaneResponse
import fr.candelaresi.serelina.contract.TimelineSegmentResponse
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.journal.JournalDay
import fr.candelaresi.serelina.ui.journal.JournalGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.JsonObject

private fun entry(id: String, type: String = "sleep", outing: String? = null) =
    JournalEntryResponse(EventResponse(id, "p", type, "2026-12-20T14:00:00Z", null, null, JsonObject(emptyMap()), null, "2026-12-20T14:00:00Z", "2026-12-20T14:00:00Z"), outing)

class EntryListTest {
    @Test
    fun ce_qui_se_passe_pendant_une_sortie_vient_juste_apres_elle() {
        val entries = listOf(entry("soir"), entry("tetee", outing = "sortie"), entry("couche"), entry("sortie", "outing"), entry("matin"))
        assertEquals(listOf("soir", "couche", "sortie", "tetee", "matin"), entries.underTheirOuting().map { it.event.id })
    }

    /** La sortie est dans un autre jour, ou filtrée : sa saisie ne disparaît pas. */
    @Test
    fun sans_sa_sortie_une_saisie_garde_sa_place() {
        val entries = listOf(entry("tetee", outing = "ailleurs"), entry("couche"))
        assertEquals(entries, entries.underTheirOuting())
    }

    @Test
    fun un_type_inconnu_de_cette_version_ne_casse_rien() {
        fun segment(type: String, running: Boolean = false) = TimelineSegmentResponse("e", type, "2026-12-20T02:00:00Z", "2026-12-20T03:00:00Z", running)
        val day = JournalDay.of(
            JournalDayResponse(
                "2026-12-20T14:00:00Z", "2026-12-20", "2026-12-19T23:00:00Z", "2026-12-20T23:00:00Z",
                lanes = listOf(JournalLaneResponse("sleep", listOf(segment("sleep", running = true), segment("teleport"))), JournalLaneResponse("magic", emptyList())),
                outings = null, entries = listOf(entry("x", "teleport"), entry("s")), summary = emptyList(),
            ),
        )
        assertEquals(listOf(JournalGroup.Sleep), day.lanes.map { it.group })
        assertNull(day.lanes.single().marks.single().to)
        assertEquals(listOf("s"), day.marks(setOf(EventKind.Sleep)).map { it.eventId })
    }
}
