package fr.candelaresi.serelina.ui.today

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.contract.QuickEntryResponse
import fr.candelaresi.serelina.contract.TimerActionRequest
import fr.candelaresi.serelina.contract.TodayResponse
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.TimerAction
import fr.candelaresi.serelina.ui.live.LiveSocket
import fr.candelaresi.serelina.ui.live.LiveUpdates
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject

private object NoSocket : LiveSocket {
    override suspend fun listen(householdId: String, onNotice: suspend (LiveNotice) -> Unit) = Unit
}

private val feed = EventResponse(
    "tetee", "lea", "breastfeeding", "2026-12-20T14:00:00Z", null, null, JsonObject(emptyMap()), null, "2026-12-20T14:00:00Z", "2026-12-20T14:00:00Z",
)

class TodayModelTest : ModelTest() {
    /** Ce qui est parti au serveur, hors la lecture d'Aujourd'hui. */
    private val sent = mutableListOf<HttpRequestData>()
    private var reads = 0
    private var served = ""
    private var preferences = DisplayPreferencesBody()
    private var refusal: String? = null
    private var lost = false
    private var held: CompletableDeferred<Unit>? = null

    /** L'avance du serveur : le téléphone retarde de dix minutes. */
    private var ahead = 10.minutes
    private var running = emptyList<EventResponse>()
    private var stored = feed

    private val server = FakeServer { request ->
        val path = request.url.encodedPath
        if (path.endsWith("/today")) {
            reads++
            served = (Clock.System.now() + ahead).toString()
            val today = TodayResponse(served, "lea", "day", "day", emptyList(), timers = running, quickEntry = QuickEntryResponse(emptyList()))
            return@FakeServer json(ApiJson.encodeToString(today))
        }
        sent += request
        held?.await()
        if (lost) throw IOException("réponse perdue")
        refusal?.let { return@FakeServer error(HttpStatusCode.Conflict, it) }
        when {
            path.endsWith("/display-preferences") -> json(ApiJson.encodeToString(preferences))
            "/features/" in path -> json(ApiJson.encodeToString(MePerson("lea", "child", features = emptyList())))
            else -> json(ApiJson.encodeToString(stored))
        }
    }
    private val model = TodayModel(
        SerelinaApi(server.client),
        LiveUpdates(AccountSession(server.client), NoSocket),
        PersonKey("foyer", "lea"),
        TimeZone.UTC,
    )

    /** La [count]-ième lecture est à l'écran, et plus rien ne court. */
    private suspend fun awaitRead(count: Int) {
        await { reads == count && model.today.value.value?.serverNow == served }
        awaitIdle(model, loops = 2)
    }

    private fun calls() = sent.map { "${it.method.value} ${it.url.encodedPath.substringAfterLast('/')}" }
    private fun body(index: Int) = (sent[index].body as TextContent).text

    @Test
    fun les_chronos_suivent_l_heure_du_serveur() = runTest {
        awaitRead(1)
        assertTrue(model.clock.offset > 9.minutes)
    }

    @Test
    fun un_double_appui_ne_part_qu_une_fois_puis_l_ecran_se_recharge() = runTest {
        awaitRead(1)
        held = CompletableDeferred()
        repeat(2) { model.timer(feed, TimerAction.Stop) }
        held!!.complete(Unit)
        awaitRead(2)
        assertEquals(listOf("POST timer"), calls())
        assertTrue("stop" in body(0))
        assertNull(model.refused)
    }

    @Test
    fun se_raviser_de_cote_pendant_l_envoi_envoie_ensuite_le_dernier_touche() = runTest {
        awaitRead(1)
        held = CompletableDeferred()
        model.switchSide(feed, Side.Right)
        await { sent.isNotEmpty() }
        model.switchSide(feed, Side.Left)
        assertEquals(TodayButton.SwitchSide(feed.id, Side.Left), model.busy)
        held!!.complete(Unit)
        awaitRead(3)
        assertEquals(listOf("POST timer", "POST timer"), calls())
        assertTrue("\"side\":\"right\"" in body(0))
        assertTrue("\"side\":\"left\"" in body(1))
        assertNull(model.busy)
    }

    @Test
    fun un_minuteur_deja_arrete_ailleurs_n_est_pas_un_echec() = runTest {
        awaitRead(1)
        refusal = "TIMER_NOT_RUNNING"
        model.timer(feed, TimerAction.Stop)
        awaitRead(2)
        assertNull(model.refused)
    }

    @Test
    fun une_tetee_sans_reponse_repart_avec_le_meme_identifiant() = runTest {
        awaitRead(1)
        lost = true
        model.startFeed(Side.Right)
        awaitRead(2)
        assertEquals(ApiProblem.Unreachable, model.refused)
        lost = false
        model.startFeed(Side.Right)
        awaitRead(3)
        model.startFeed(Side.Right)
        awaitRead(4)
        val ids = sent.map { it.url.encodedPath }
        assertEquals(ids[0], ids[1])
        assertTrue(ids[1] != ids[2])
        assertTrue("\"firstSide\":\"right\"" in body(0))
    }

    @Test
    fun plus_tard_ecarte_la_suggestion_sans_toucher_aux_autres_reglages() = runTest {
        preferences = DisplayPreferencesBody(dismissedSuggestions = listOf("autre"))
        awaitRead(1)
        model.answerSuggestion(accept = false)
        awaitRead(2)
        assertEquals(
            PatchDisplayPreferencesRequest(dismissedSuggestions = listOf("autre", NIGHT_AND_NAPS)),
            ApiJson.decodeFromString(body(1)),
        )
    }

    @Test
    fun activer_ajoute_le_graphique_a_qui_a_compose_ses_tendances() = runTest {
        preferences = DisplayPreferencesBody(trendCharts = listOf("sleep"))
        awaitRead(1)
        model.answerSuggestion(accept = true)
        awaitRead(2)
        assertEquals(listOf("PUT night_and_naps", "GET display-preferences", "PATCH display-preferences"), calls())
        assertEquals(
            PatchDisplayPreferencesRequest(trendCharts = listOf("sleep", NIGHT_AND_NAPS), dismissedSuggestions = listOf(NIGHT_AND_NAPS)),
            ApiJson.decodeFromString(body(2)),
        )
    }

    @Test
    fun activer_garde_les_tendances_par_defaut() = runTest {
        preferences = DisplayPreferencesBody(trendCharts = emptyList())
        awaitRead(1)
        model.answerSuggestion(accept = true)
        awaitRead(2)
        assertEquals(PatchDisplayPreferencesRequest(dismissedSuggestions = listOf(NIGHT_AND_NAPS)), ApiJson.decodeFromString(body(2)))
    }

    @Test
    fun une_tetee_ne_commence_jamais_dans_le_futur_du_serveur() = runTest {
        awaitRead(1)
        // Un téléphone à peine en avance : l'écran ne bouge pas, mais le serveur refuserait son heure.
        ahead = 10.minutes - 1.seconds
        model.retry()
        awaitRead(2)
        model.startFeed(Side.Left)
        awaitRead(3)
        val started = Instant.parse(ApiJson.decodeFromString<PutEventRequest>(body(0)).startedAt)
        assertTrue(started <= Clock.System.now() + ahead)
    }

    @Test
    fun une_tetee_retrouvee_a_l_ecran_libere_son_identifiant() = runTest {
        awaitRead(1)
        lost = true
        model.startFeed(Side.Right)
        awaitRead(2)
        lost = false
        running = listOf(feed.copy(id = sent[0].url.encodedPath.substringAfterLast('/')))
        model.retry()
        awaitRead(3)
        running = emptyList()
        model.startFeed(Side.Left)
        awaitRead(4)
        assertTrue(sent[0].url.encodedPath != sent[1].url.encodedPath)
    }

    @Test
    fun une_tetee_deja_finie_en_demarre_une_nouvelle() = runTest {
        awaitRead(1)
        stored = feed.copy(endedAt = "2026-12-20T14:10:00Z")
        model.startFeed(Side.Right)
        awaitRead(2)
        assertEquals(2, sent.size)
        assertTrue(sent[0].url.encodedPath != sent[1].url.encodedPath)
    }

    @Test
    fun le_bouton_reste_occupe_jusqu_a_la_nouvelle_lecture_puis_l_echec_s_efface() = runTest {
        awaitRead(1)
        lost = true
        held = CompletableDeferred()
        model.timer(feed, TimerAction.Stop)
        assertTrue(model.isBusy(feed, TimerAction.Stop))
        held!!.complete(Unit)
        awaitRead(2)
        assertNull(model.busy)
        assertEquals(ApiProblem.Unreachable, model.refused)
    }

    @Test
    fun le_grand_bouton_demarre_une_contraction_et_un_appui_par_erreur_l_efface() = runTest {
        awaitRead(1)
        held = CompletableDeferred()
        repeat(2) { model.startContraction() }
        held!!.complete(Unit)
        awaitRead(2)
        val started = ApiJson.decodeFromString<PutEventRequest>(body(0))
        assertEquals("contraction" to null, started.type to started.endedAt)
        model.cancel(feed.copy(id = "contraction"))
        awaitRead(3)
        assertEquals("DELETE contraction", calls().last())
        assertEquals(2, sent.size)
    }

    /** Une contraction dure une minute : un nouvel essai ne doit pas l'allonger. */
    @Test
    fun la_fin_d_une_contraction_garde_l_heure_du_premier_appui() = runTest {
        val contraction = feed.copy(id = "contraction", type = "contraction")
        awaitRead(1)
        lost = true
        model.timer(contraction, TimerAction.Stop)
        awaitRead(2)
        lost = false
        model.timer(contraction, TimerAction.Stop)
        awaitRead(3)
        val (first, second) = List(2) { ApiJson.decodeFromString<TimerActionRequest>(body(it)).at }
        assertTrue(first != null && Instant.parse(first) <= Clock.System.now() + ahead)
        assertEquals(first, second)
    }

    @Test
    fun deux_parents_qui_appuient_en_meme_temps_ne_voient_pas_d_echec() = runTest {
        awaitRead(1)
        refusal = "TIMER_LIMIT_REACHED"
        running = listOf(feed.copy(id = "de l'autre parent", type = "contraction"))
        model.startContraction()
        awaitRead(2)
        assertNull(model.refused)
    }

    @Test
    fun une_contraction_sans_reponse_repart_avec_le_meme_identifiant() = runTest {
        awaitRead(1)
        lost = true
        model.startContraction()
        awaitRead(2)
        lost = false
        model.startContraction()
        awaitRead(3)
        assertEquals(sent[0].url.encodedPath, sent[1].url.encodedPath)
    }
}
