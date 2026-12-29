package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MeResponse
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

class AccountSessionTest {
    @Test
    fun se_connecter_range_le_jeton_et_les_appels_suivants_le_portent() = runTest {
        val server = FakeServer { session("jeton-neuf") }
        val session = AccountSession(server.client)
        assertIs<ApiResult.Success<*>>(session.login("camille@example.test", "secret"))
        assertEquals(SessionState.SignedIn(me()), session.state.value)
        assertEquals("jeton-neuf", server.tokens.token)

        server.answer = { me() }
        session.refresh()
        assertEquals("Bearer jeton-neuf", server.requests.last().headers[HttpHeaders.Authorization])
    }

    @Test
    fun un_mot_de_passe_faux_ne_touche_pas_a_la_session() = runTest {
        val server = FakeServer { error(HttpStatusCode.Unauthorized, "INVALID_CREDENTIALS") }
        val session = AccountSession(server.client)
        val problem = session.login("camille@example.test", "faux").problem
        assertEquals(ErrorCode.INVALID_CREDENTIALS, (problem as ApiProblem.Refused).code)
        assertEquals(SessionState.Starting, session.state.value)
    }

    @Test
    fun une_session_expiree_deconnecte_et_efface_le_jeton() = runTest {
        val server = FakeServer(storedToken = "vieux") { unauthenticated() }
        val session = AccountSession(server.client)
        session.refresh()
        assertEquals(SessionState.SignedOut, session.state.value)
        assertNull(server.tokens.token)
    }

    @Test
    fun une_panne_a_l_ouverture_garde_le_jeton() = runTest {
        val server = FakeServer(storedToken = "jeton") { throw Error("hors ligne") }
        val session = AccountSession(server.client)
        session.refresh()
        assertEquals(SessionState.Unavailable(ApiProblem.Unreachable), session.state.value)
        assertEquals("jeton", server.tokens.token)
    }

    @Test
    fun une_panne_une_fois_connecte_ne_change_rien() = runTest {
        val server = FakeServer(storedToken = "jeton") { me() }
        val session = AccountSession(server.client)
        session.refresh()
        server.answer = { error(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE") }
        session.refresh()
        assertEquals(SessionState.SignedIn(me()), session.state.value)
    }

    @Test
    fun une_reponse_en_retard_ne_ferme_pas_la_session_ouverte_entre_temps() = runTest {
        val late = CompletableDeferred<Unit>()
        val server = FakeServer(storedToken = "vieux") { request ->
            if (request.url.encodedPath.endsWith("/me")) {
                late.await()
                unauthenticated()
            } else {
                session("neuf")
            }
        }
        val session = AccountSession(server.client)
        val refresh = launch { session.refresh() }
        while (server.requests.isEmpty()) yield()
        session.login("camille@example.test", "secret")
        late.complete(Unit)
        refresh.join()
        assertEquals(SessionState.SignedIn(me()), session.state.value)
        assertEquals("neuf", server.tokens.token)
    }

    @Test
    fun sur_le_web_non_plus_ou_il_n_y_a_pas_de_jeton_a_comparer() = runTest {
        val late = CompletableDeferred<Unit>()
        val server = FakeServer(clientName = null) { request ->
            if (request.url.encodedPath.endsWith("/me")) {
                late.await()
                unauthenticated()
            } else {
                session(token = null)
            }
        }
        val session = AccountSession(server.client)
        val refresh = launch { session.refresh() }
        while (server.requests.isEmpty()) yield()
        session.login("camille@example.test", "secret")
        late.complete(Unit)
        refresh.join()
        assertEquals(SessionState.SignedIn(me()), session.state.value)
    }

    @Test
    fun deconnecte_une_panne_garde_le_formulaire_de_connexion() = runTest {
        val server = FakeServer { unauthenticated() }
        val session = AccountSession(server.client)
        session.refresh()
        server.answer = { throw Error("hors ligne") }
        session.refresh()
        assertEquals(SessionState.SignedOut, session.state.value)
    }

    @Test
    fun se_deconnecter_efface_le_jeton_sauf_en_cas_de_panne() = runTest {
        val server = FakeServer { session("jeton") }
        val session = AccountSession(server.client)
        session.login("camille@example.test", "secret")

        server.answer = { throw Error("hors ligne") }
        assertEquals(ApiProblem.Unreachable, session.logout().problem)
        assertEquals("jeton", server.tokens.token)

        server.answer = { respond("", HttpStatusCode.NoContent) }
        assertEquals(ApiResult.Success(Unit), session.logout())
        assertEquals(SessionState.SignedOut, session.state.value)
        assertNull(server.tokens.token)
    }

    @Test
    fun se_deconnecter_d_une_session_deja_fermee_reussit() = runTest {
        val server = FakeServer(storedToken = "vieux") { unauthenticated() }
        val session = AccountSession(server.client)
        assertEquals(ApiResult.Success(Unit), session.logout())
        assertEquals(SessionState.SignedOut, session.state.value)
    }

    @Test
    fun une_reponse_en_retard_ne_ramene_pas_l_ancien_foyer() = runTest {
        val late = CompletableDeferred<Unit>()
        val server = FakeServer(storedToken = "jeton") { request ->
            if (request.url.encodedPath.endsWith("/me")) {
                late.await()
                me("foyer-1")
            } else {
                me("foyer-2")
            }
        }
        val session = AccountSession(server.client)
        val refresh = launch { session.refresh() }
        while (server.requests.isEmpty()) yield()
        session.acceptInvitation("invitation")
        late.complete(Unit)
        refresh.join()
        assertEquals(SessionState.SignedIn(me("foyer-2")), session.state.value)
    }

    @Test
    fun un_compte_cree_aux_etats_unis_commence_en_unites_imperiales() = runTest {
        val changed = ApiJson.encodeToString(me().copy(units = "imperial"))
        val server = FakeServer { if (it.method == HttpMethod.Patch) json(changed) else session("jeton") }
        val session = AccountSession(server.client) { "US" }
        assertEquals("imperial", (session.verifyEmail("lien", "secret") as ApiResult.Success).value.units)
        assertTrue("\"units\":\"imperial\"" in (server.requests.last().body as TextContent).text)
        assertEquals("imperial", (session.state.value as SessionState.SignedIn).me.units)
    }

    @Test
    fun si_les_unites_ne_partent_pas_le_compte_est_confirme_quand_meme() = runTest {
        val server = FakeServer { if (it.method == HttpMethod.Patch) throw Error("hors ligne") else session("jeton") }
        val result = AccountSession(server.client) { "US" }.verifyEmail("lien", "secret")
        assertEquals("metric", assertIs<ApiResult.Success<MeResponse>>(result).value.units)
    }

    @Test
    fun ailleurs_les_unites_restent_metriques_sans_autre_appel() = runTest {
        val server = FakeServer { session("jeton") }
        AccountSession(server.client) { "GB" }.verifyEmail("lien", "secret")
        assertEquals(1, server.requests.size)
    }
}
