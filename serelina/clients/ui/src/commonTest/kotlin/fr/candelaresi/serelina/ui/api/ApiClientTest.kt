package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull

class ApiClientTest {
    @Test
    fun lit_la_version_et_ignore_un_champ_inconnu() = runTest {
        val server = FakeServer { json("""{"version":"1.2.3","serverNow":"2026-01-01T00:00:00Z","champFutur":true}""") }
        val result = SerelinaApi(server.client).version()
        assertEquals("1.2.3", (result as ApiResult.Success).value.version)
        assertEquals("https://api.example.test/v1/version", server.requests.single().url.toString())
    }

    @Test
    fun chaque_appel_se_presente_et_porte_le_jeton() = runTest {
        val server = FakeServer(storedToken = "jeton") { respond("", HttpStatusCode.NoContent) }
        assertEquals(ApiResult.Success(Unit), server.client.post<LoginRequest, Unit>(ApiPaths.AUTH_LOGIN, LoginRequest("a", "b")))
        val headers = server.requests.single().headers
        assertEquals(ApiHeaders.REQUESTED_WITH_VALUE, headers[ApiHeaders.REQUESTED_WITH])
        assertEquals(ApiHeaders.CLIENT_IOS, headers[ApiHeaders.CLIENT])
        assertEquals("Bearer jeton", headers[HttpHeaders.Authorization])
    }

    @Test
    fun sans_session_pas_d_en_tete_d_autorisation() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.NoContent) }
        server.client.get<Unit>("/v1/x")
        assertNull(server.requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun un_refus_garde_son_code_son_champ_et_l_identifiant_de_la_requete() = runTest {
        val server = FakeServer { error(HttpStatusCode.BadRequest, "VALIDATION_FAILED", field = "email") }
        assertEquals(ApiProblem.Refused(ErrorCode.VALIDATION_FAILED, 400, "email", "req-1"), server.client.get<Unit>("/v1/x").problem)
    }

    @Test
    fun un_code_inconnu_ou_une_page_d_erreur_reste_un_refus() = runTest {
        val server = FakeServer { error(HttpStatusCode.Conflict, "CODE_DU_FUTUR") }
        assertEquals(ApiProblem.Refused(null, 409, null, "req-1"), server.client.get<Unit>("/v1/x").problem)
        server.answer = { respond("<html>Bad gateway</html>", HttpStatusCode.BadGateway) }
        assertEquals(ApiProblem.Refused(null, 502), server.client.get<Unit>("/v1/x").problem)
    }

    @Test
    fun une_panne_de_reseau_est_un_resultat_meme_sous_forme_d_Error_ou_d_annulation() = runTest {
        val server = FakeServer { throw Error("Failed to fetch") }
        assertEquals(ApiProblem.Unreachable, server.client.get<Unit>("/v1/x").problem)
        server.answer = { throw CancellationException("réseau perdu") }
        assertEquals(ApiProblem.Unreachable, server.client.get<Unit>("/v1/x").problem)
    }

    @Test
    fun une_reponse_illisible_n_est_pas_une_panne_de_reseau() = runTest {
        val server = FakeServer { json("""{"autre":1}""") }
        assertEquals(ApiProblem.Unreadable, SerelinaApi(server.client).version().problem)
    }

    @Test
    fun fermer_l_ecran_pendant_un_appel_n_est_pas_une_panne() = runTest {
        val server = FakeServer { awaitCancellation() }
        var answered = false
        val screen = launch {
            server.client.get<Unit>("/v1/x")
            answered = true
        }
        while (server.requests.isEmpty()) yield()
        screen.cancelAndJoin()
        assertFalse(answered)
    }

    @Test
    fun un_chemin_se_remplit_dans_l_ordre_et_encode_ses_valeurs() {
        assertEquals("/v1/households/h/persons/a%2Fb", ApiPaths.HOUSEHOLD_PERSON.with("h", "a/b"))
        assertFailsWith<NoSuchElementException> { ApiPaths.HOUSEHOLD_PERSON.with("h") }
        assertFailsWith<IllegalArgumentException> { ApiPaths.HOUSEHOLD.with("h", "p") }
    }
}
