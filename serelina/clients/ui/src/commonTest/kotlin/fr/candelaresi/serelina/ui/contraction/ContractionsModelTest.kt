package fr.candelaresi.serelina.ui.contraction

import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.live.LiveSocket
import fr.candelaresi.serelina.ui.live.LiveUpdates
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject

private object NoSocket : LiveSocket {
    override suspend fun listen(householdId: String, onNotice: suspend (LiveNotice) -> Unit) = Unit
}

class ContractionsModelTest : ModelTest() {
    private val held = CompletableDeferred<Unit>()
    private var lost = false
    private var refusal: String? = null

    /** De quand date Aujourd'hui, à l'écran. */
    private var todayRead = "10:00"
    private var beforeTodayIsRead: () -> Unit = {}
    private val server = FakeServer { request ->
        held.await()
        if (lost) throw IOException("coupé")
        refusal?.let { return@FakeServer error(HttpStatusCode.NotFound, it) }
        val id = request.url.encodedPath.substringAfterLast('/')
        json(ApiJson.encodeToString(EventResponse(id, "maman", "contraction", START, END, null, JsonObject(emptyMap()), null, START, END)))
    }
    private val model = ContractionsModel(
        SerelinaApi(server.client),
        LiveUpdates(AccountSession(server.client), NoSocket),
        PersonKey("foyer", "maman"),
        refreshToday = { beforeTodayIsRead() },
        todayRead = { todayRead },
    )
    private val contraction = ContractionResponse("a", START, END, 60, intensity = "mild")

    private fun sent() = server.requests.map { it.url.encodedPath.substringAfterLast('/') to (it.body as TextContent).text.substringAfter("intensity\":").removeSuffix("}}") }

    private suspend fun answerAll() {
        held.complete(Unit)
        awaitIdle(model, loops = 0)
    }

    @Test
    fun se_raviser_pendant_l_envoi_n_envoie_ensuite_que_le_dernier_choix() = runTest {
        model.choose("a", Intensity.Mild)
        await { server.requests.size == 1 }
        model.choose("a", Intensity.Moderate)
        model.choose("a", null)
        // Affiché tout de suite, avant la réponse.
        assertNull(model.intensityOf(contraction))
        answerAll()
        assertEquals(listOf("a" to "\"mild\"", "a" to "null"), sent())
        assertEquals(Intensity.Mild, model.intensityOf(contraction))
    }

    @Test
    fun le_choix_reste_affiche_jusqu_a_la_nouvelle_lecture() = runTest {
        var shown: Intensity? = null
        beforeTodayIsRead = { shown = model.intensityOf(contraction) }
        model.choose("a", Intensity.Strong)
        answerAll()
        assertEquals(Intensity.Strong, shown)
        assertNull(model.refused)
    }

    @Test
    fun la_contraction_suivante_n_efface_pas_le_choix_de_la_precedente() = runTest {
        model.choose("a", Intensity.Mild)
        await { server.requests.size == 1 }
        model.choose("a", Intensity.Strong)
        model.choose("b", Intensity.Moderate)
        answerAll()
        // Sans fil principal unique dans un test, « a » et « b » peuvent partir dans un ordre ou dans l'autre.
        assertEquals(listOf("\"mild\"", "\"strong\""), sent().filter { it.first == "a" }.map { it.second })
        assertEquals(listOf("b" to "\"moderate\""), sent().filter { it.first == "b" })
    }

    /** L'autre parent l'a annulée entre-temps. */
    @Test
    fun une_contraction_effacee_ailleurs_n_est_pas_un_echec() = runTest {
        refusal = "NOT_FOUND"
        model.choose("a", Intensity.Strong)
        answerAll()
        assertNull(model.refused)
    }

    @Test
    fun sans_reseau_l_ecran_le_dit_jusqu_a_la_lecture_suivante() = runTest {
        lost = true
        model.choose("a", Intensity.Strong)
        answerAll()
        assertEquals(ApiProblem.Unreachable, model.refused)
        todayRead = "10:05"
        assertNull(model.refused)
    }
}

private const val START = "2026-12-20T10:00:00Z"
private const val END = "2026-12-20T10:01:00Z"
