package fr.candelaresi.serelina.ui.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.ServerResponseException
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** `MockEngine` joue le serveur, comme un `HttpMessageHandler` de test en .NET. */
class SerelinaApiTest {
    private fun api(status: HttpStatusCode, body: String, onUrl: (String) -> Unit = {}) = SerelinaApi(
        "https://api.example.test",
        HttpClient(MockEngine { request ->
            onUrl(request.url.toString())
            respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
        }),
    )

    @Test
    fun lit_la_version_et_ignore_un_champ_inconnu() = runTest {
        var url = ""
        val json = """{"version":"1.2.3","serverNow":"2026-01-01T00:00:00Z","champFutur":true}"""
        assertEquals("1.2.3", api(HttpStatusCode.OK, json) { url = it }.version().version)
        assertEquals("https://api.example.test/v1/version", url)
    }

    @Test
    fun une_reponse_d_erreur_leve_une_exception() = runTest {
        assertFailsWith<ServerResponseException> { api(HttpStatusCode.ServiceUnavailable, "{}").version() }
    }
}
