package fr.candelaresi.serelina.ui.log

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.navigation.Panel
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Un serveur qui retient la première saisie de chaque identifiant, comme le vrai. */
class EntryModelTest : ModelTest() {
    private val stored = mutableMapOf<String, EventResponse>()

    /** La réponse se perd, mais la saisie est arrivée. */
    private var lost = false
    private var refusal: String? = null
    private var now = Instant.parse("2025-12-02T13:00:00.123456Z")
    private var saved = 0
    private var unseen: Panel? = null

    private val server = FakeServer { request ->
        val id = request.url.encodedPath.substringAfterLast('/')
        refusal?.let { return@FakeServer error(HttpStatusCode.Conflict, it) }
        if (request.method == HttpMethod.Put) {
            val sent = ApiJson.decodeFromString<PutEventRequest>(request.text)
            if (id !in stored) stored[id] = EventResponse(id, sent.personId, sent.type, sent.startedAt, null, null, sent.details, null, sent.startedAt, sent.startedAt)
        }
        if (lost) throw IOException("coupé")
        json(ApiJson.encodeToString(stored.getValue(id)))
    }
    private val model = EntryModel(SerelinaApi(server.client), PersonKey("foyer", "lea"), { now }, onSaved = { saved++ }, onUnseen = { unseen = it })

    private val HttpRequestData.text get() = (body as TextContent).text
    private suspend fun save(draft: EntryDraft) {
        model.save(draft)
        await { !model.sending }
    }

    @Test
    fun sans_reponse_la_meme_saisie_repart_a_l_identique() = runTest {
        lost = true
        val draft = EntryDraft.bottle("biberon", Moment.Now, 120, null)
        save(draft)
        assertEquals(ApiProblem.Unreachable, model.problem)
        lost = false
        now += 2.minutes
        save(draft)
        assertNull(model.problem)
        assertEquals("biberon", assertNotNull(model.done).id)
        assertEquals(server.requests[0].text, server.requests[1].text)
        assertEquals(2, server.requests.size)
    }

    @Test
    fun une_saisie_changee_apres_une_reponse_perdue_corrige_celle_deja_arrivee() = runTest {
        lost = true
        save(EntryDraft.bottle("biberon", Moment.Now, 120, BottleContents.Formula))
        lost = false
        save(EntryDraft.bottle("biberon", Moment.Now, 150, null))
        val fix = server.requests.last()
        assertEquals(HttpMethod.Patch, fix.method)
        assertEquals(JsonObject(mapOf("volumeMl" to JsonPrimitive(150), "contents" to JsonNull)), ApiJson.decodeFromString<PatchEventRequest>(fix.text).details)
    }

    @Test
    fun un_refus_recharge_aujourd_hui_qui_etait_en_retard() = runTest {
        refusal = "TIMER_LIMIT_REACHED"
        save(EntryDraft.feed("tetee", Side.Left))
        assertEquals(1, saved)
        assertNull(model.done)
    }

    @Test
    fun une_couche_sans_selles_n_a_pas_de_consistance() {
        assertNull(EntryDraft.diaper("couche", Moment.Now, Diaper.Wet, Consistency.Soft).details["consistency"])
        assertEquals(JsonPrimitive("soft"), EntryDraft.diaper("couche", Moment.Now, Diaper.Both, Consistency.Soft).details["consistency"])
    }

    @Test
    fun une_reponse_arrivee_apres_la_fermeture_ne_touche_pas_la_feuille_suivante() = runTest {
        lost = true
        model.opened("premiere")
        // Le faux serveur répond tout de suite : fermer avant d'envoyer revient à fermer pendant l'envoi.
        model.closed("premiere")
        save(EntryDraft.bottle("biberon", Moment.Now, 120, null))
        model.opened("suivante")
        assertNull(model.problem)
        assertEquals(Panel.NotSaved(Panel.Entry(EventKind.Bottle, "lea"), unsure = true), unseen)
    }
}
