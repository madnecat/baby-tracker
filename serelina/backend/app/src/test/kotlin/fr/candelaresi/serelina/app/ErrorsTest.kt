package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.server.application.Application
import io.ktor.server.request.receive
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ErrorsTest {
    @Serializable
    data class Body(val name: String)

    private val routesForTests: Application.() -> Unit = {
        routing {
            get("/v1/test/boom") { error("secret-dans-le-message") }
            get("/v1/test/expected") { throw ApiException(ErrorCode.FORBIDDEN_ROLE, "Parents only") }
            post("/v1/test/body") { call.respondText(call.receive<Body>().name) }
        }
    }

    private suspend fun HttpResponse.error(): ApiError = ApiJson.decodeFromString(bodyAsText())

    @Test
    fun `une adresse inconnue repond NOT_FOUND au format commun`() = serelinaTest {
        val response = api().get("/v1/nexiste-pas")
        assertEquals(404, response.status.value)
        assertEquals(ApiError(ErrorCode.NOT_FOUND, "Not found"), response.error())
    }

    @Test
    fun `une erreur prevue garde son code et son statut`() = serelinaTest(extra = routesForTests) {
        val response = api().get("/v1/test/expected")
        assertEquals(403, response.status.value)
        assertEquals(ErrorCode.FORBIDDEN_ROLE, response.error().code)
    }

    @Test
    fun `une erreur non prevue ne renvoie ni message, ni pile d'appels, ni version`() = serelinaTest(extra = routesForTests) {
        val response = api().get("/v1/test/boom")
        assertEquals(500, response.status.value)
        val text = response.bodyAsText()
        assertEquals(ApiError(ErrorCode.INTERNAL_ERROR, "Internal error"), ApiJson.decodeFromString(text))
        assertFalse(text.contains("secret"))
        assertFalse(text.contains("Exception"))
        assertFalse(response.headers.names().any { it.equals("Server", ignoreCase = true) })
    }

    @Test
    fun `un corps illisible donne VALIDATION_FAILED sans recopier ce qui a ete envoye`() = serelinaTest(extra = routesForTests) {
        val response = api().post("/v1/test/body") {
            header(ApiHeaders.REQUESTED_WITH, ApiHeaders.REQUESTED_WITH_VALUE)
            contentType(ContentType.Application.Json)
            setBody("""{"nom-fictif": "Alice Exemple"}""")
        }
        assertEquals(400, response.status.value)
        assertEquals(ErrorCode.VALIDATION_FAILED, response.error().code)
        assertFalse(response.bodyAsText().contains("Alice"))
    }

    @Test
    fun `un corps sans Content-Type JSON donne VALIDATION_FAILED, pas 500 (P-15)`() = serelinaTest(extra = routesForTests) {
        // Content-Type autre que JSON (ou absent) : la requête est mal formée, pas une erreur du serveur.
        // Sans ce traitement, elle tombait en 500 et écrivait une pile en ERROR à chaque appel.
        val response = api().post("/v1/test/body") {
            header(ApiHeaders.REQUESTED_WITH, ApiHeaders.REQUESTED_WITH_VALUE)
            contentType(ContentType.Text.Plain)
            setBody("""{"name": "Alice Exemple"}""")
        }
        assertEquals(400, response.status.value)
        assertEquals(ErrorCode.VALIDATION_FAILED, response.error().code)
        assertFalse(response.bodyAsText().contains("Alice"))
    }
}
