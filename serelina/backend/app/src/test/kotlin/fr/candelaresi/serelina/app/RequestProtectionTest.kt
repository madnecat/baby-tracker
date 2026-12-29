package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.options
import io.ktor.client.request.post
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.content.ChannelWriterContent
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.server.response.respondText
import io.ktor.server.routing.delete
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import io.ktor.utils.io.writeStringUtf8
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RequestProtectionTest {
    private val writeRoutes: io.ktor.server.application.Application.() -> Unit = {
        routing {
            post("/v1/test/write") { call.respondText("ok") }
            put("/v1/test/write") { call.respondText("ok") }
            patch("/v1/test/write") { call.respondText("ok") }
            delete("/v1/test/write") { call.respondText("ok") }
        }
    }

    @Test
    fun `toute requete qui modifie exige X-Requested-With serelina, avec ou sans jeton`() = serelinaTest(extra = writeRoutes) {
        for (method in listOf(HttpMethod.Post, HttpMethod.Put, HttpMethod.Patch, HttpMethod.Delete)) {
            for (auth in listOf(null, "Bearer jeton-fictif")) {
                val refused = api().request("/v1/test/write") {
                    this.method = method
                    auth?.let { header(HttpHeaders.Authorization, it) }
                }
                assertEquals(403, refused.status.value, "$method sans en-tête")
                assertEquals(ErrorCode.CLIENT_HEADER_MISSING, ApiJson.decodeFromString<ApiError>(refused.bodyAsText()).code)

                val wrong = api().request("/v1/test/write") {
                    this.method = method
                    header(ApiHeaders.REQUESTED_WITH, "XMLHttpRequest")
                }
                assertEquals(403, wrong.status.value, "$method avec une autre valeur")

                val accepted = api().request("/v1/test/write") {
                    this.method = method
                    auth?.let { header(HttpHeaders.Authorization, it) }
                    header(ApiHeaders.REQUESTED_WITH, ApiHeaders.REQUESTED_WITH_VALUE)
                }
                assertEquals(200, accepted.status.value, "$method avec l'en-tête")
            }
        }
    }

    @Test
    fun `GET n'a pas besoin de l'en-tete`() = serelinaTest {
        assertEquals(200, api().get("/v1/version").status.value)
    }

    @Test
    fun `CORS autorise seulement l'origine exacte du web`() = serelinaTest(extra = writeRoutes) {
        val ok = api().options("/v1/test/write") {
            header(HttpHeaders.Origin, WEB_ORIGIN)
            header(HttpHeaders.AccessControlRequestMethod, "POST")
            header(HttpHeaders.AccessControlRequestHeaders, ApiHeaders.REQUESTED_WITH)
        }
        assertEquals(200, ok.status.value)
        assertEquals(WEB_ORIGIN, ok.headers[HttpHeaders.AccessControlAllowOrigin])
        assertEquals("true", ok.headers[HttpHeaders.AccessControlAllowCredentials])

        for (origin in listOf("https://baby.candelaresi.fr", "https://serelina.candelaresi.fr.example", "http://serelina.candelaresi.fr")) {
            val refused = api().options("/v1/test/write") {
                header(HttpHeaders.Origin, origin)
                header(HttpHeaders.AccessControlRequestMethod, "POST")
            }
            assertNull(refused.headers[HttpHeaders.AccessControlAllowOrigin], origin)
        }
    }

    @Test
    fun `une requete forgee depuis un autre sous-domaine est refusee meme si le navigateur l'envoie`() = serelinaTest(extra = writeRoutes) {
        val response = api().post("/v1/test/write") { header(HttpHeaders.Origin, "https://baby.candelaresi.fr") }
        assertEquals(403, response.status.value)
    }

    @Test
    fun `les reponses portent les en-tetes de securite`() = serelinaTest {
        val response = api().get("/v1/version")
        assertEquals("nosniff", response.headers["X-Content-Type-Options"])
        assertEquals("no-referrer", response.headers["Referrer-Policy"])
        assertEquals("no-store", response.headers[HttpHeaders.CacheControl])
        assertEquals("max-age=31536000", response.headers[HttpHeaders.StrictTransportSecurity])
    }

    @Test
    fun `un corps trop gros est refuse sans etre lu en entier, taille annoncee ou non`() = serelinaTest {
        suspend fun login(body: OutgoingContent) = api().post(ApiPaths.AUTH_LOGIN) {
            header(ApiHeaders.REQUESTED_WITH, ApiHeaders.REQUESTED_WITH_VALUE)
            setBody(body)
        }
        fun json(size: Int) = """{"email":"","password":"${"x".repeat(size)}"}"""
        val announced = login(TextContent(json(300_000), ContentType.Application.Json))
        assertEquals(413, announced.status.value)
        assertEquals(ErrorCode.REQUEST_TOO_LARGE, ApiJson.decodeFromString<ApiError>(announced.bodyAsText()).code)

        val streamed = login(ChannelWriterContent({ writeStringUtf8(json(300_000)) }, ContentType.Application.Json))
        assertEquals(413, streamed.status.value)

        // En dessous, la requête est lue : ici, refusée pour son e-mail vide.
        assertEquals(400, login(TextContent(json(100_000), ContentType.Application.Json)).status.value)
    }
}
