package fr.candelaresi.serelina.ui.journal

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.live.LiveUpdates
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException
import kotlinx.serialization.json.JsonObject

private val Key = PersonKey("foyer", "lea")
private val Start = Instant.parse("2026-12-20T10:00:00Z")

class JournalModelTest : ModelTest() {
    private val event = EventResponse("e", "lea", "sleep", "$Start", null, null, JsonObject(emptyMap()), null, "$Start", "$Start")
    private var changed = 0
    private var missed: ApiProblem? = null

    private fun form(server: FakeServer) = JournalFormModel(SerelinaApi(server.client), Key, onChanged = { changed++ }, onMissed = { missed = it })

    @Test
    fun une_saisie_ajoutee_apres_coup_part_avec_ses_heures_puis_relit_le_journal() = runTest {
        val server = FakeServer { json(ApiJson.encodeToString(event.copy(endedAt = "2026-12-20T11:00:00Z"))) }
        val form = form(server)
        form.add("e", Slot(EventKind.Sleep, Start, Instant.parse("2026-12-20T11:00:00Z")), JsonObject(emptyMap()))
        await { !form.sending }
        assertEquals("e", form.done)
        assertEquals(1, changed)
        val sent = ApiJson.decodeFromString<PutEventRequest>((server.requests.single().body as TextContent).text)
        assertEquals("sleep" to "2026-12-20T11:00:00Z", sent.type to sent.endedAt)
    }

    /** Le premier essai est arrivé, mais sa réponse s'est perdue ; le créneau a changé avant le second. */
    @Test
    fun un_ajout_change_apres_une_coupure_n_est_ni_perdu_ni_double() = runTest {
        val server = FakeServer { throw IOException("coupé") }
        val form = form(server)
        val end = Instant.parse("2026-12-20T11:00:00Z")
        form.add("e", Slot(EventKind.Sleep, Start, end), JsonObject(emptyMap()))
        await { !form.sending }
        server.answer = { json(ApiJson.encodeToString(event.copy(endedAt = "$end"))) }
        form.add("e", Slot(EventKind.Sleep, Start, Instant.parse("2026-12-20T11:30:00Z")), JsonObject(emptyMap()))
        await { !form.sending }
        assertEquals(listOf("PUT", "PUT", "PATCH"), server.requests.map { it.method.value })
        assertEquals("2026-12-20T11:30:00Z", ApiJson.decodeFromString<PatchEventRequest>((server.requests.last().body as TextContent).text).endedAt)
    }

    @Test
    fun un_autre_type_apres_une_coupure_efface_d_abord_l_essai_perdu() = runTest {
        val server = FakeServer { throw IOException("coupé") }
        val form = form(server)
        form.add("e", Slot(EventKind.Sleep, Start, Start), JsonObject(emptyMap()))
        await { !form.sending }
        server.answer = { if (it.method == HttpMethod.Delete) error(HttpStatusCode.NotFound, "NOT_FOUND") else json(ApiJson.encodeToString(event.copy(id = "f", type = "outing", endedAt = "$Start"))) }
        form.add("f", Slot(EventKind.Outing, Start, Start), JsonObject(emptyMap()))
        await { !form.sending }
        assertEquals(listOf("PUT", "DELETE", "PUT"), server.requests.map { it.method.value })
        assertEquals("f", form.done)
    }

    @Test
    fun effacer_une_saisie_deja_effacee_reussit() = runTest {
        val form = form(FakeServer { error(HttpStatusCode.NotFound, "NOT_FOUND") })
        form.remove("e")
        await { !form.sending }
        assertEquals("e", form.done)
        assertNull(form.problem)
    }

    @Test
    fun un_refus_relit_le_journal_mais_pas_une_coupure() = runTest {
        val server = FakeServer { error(HttpStatusCode.BadRequest, "VALIDATION_FAILED") }
        val form = form(server)
        form.remove("e")
        await { !form.sending }
        assertNotNull(form.problem.refusal)
        assertEquals(1, changed)
        server.answer = { throw IOException("coupé") }
        form.remove("e")
        await { !form.sending }
        assertEquals(ApiProblem.Unreachable, form.problem)
        assertEquals(1, changed)
    }

    @Test
    fun deux_ecrans_du_meme_jour_partagent_une_reponse_que_refresh_relit() = runTest {
        var asked = 0
        val server = FakeServer {
            asked++
            json(ApiJson.encodeToString(JournalDayResponse("$Start", "2026-12-20", "$Start", "$Start", emptyList(), null, emptyList(), emptyList())))
        }
        val model = JournalModel(SerelinaApi(server.client), LiveUpdates(AccountSession(server.client)) { _, _ -> }, Key)
        val query = JournalQuery.Day(LocalDate(2026, 12, 20))
        assertEquals("2026-12-20", model.answer(query).first { it.value != null }.value?.date)
        model.answer(JournalQuery.Day(LocalDate(2026, 12, 20))).first { it.value != null }
        assertEquals(1, asked)
        model.refresh()
        assertEquals(2, asked)
    }
}
