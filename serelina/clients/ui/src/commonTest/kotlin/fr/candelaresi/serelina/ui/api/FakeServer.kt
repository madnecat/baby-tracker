package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.platform.FakeDevice
import fr.candelaresi.serelina.ui.platform.MemorySettings
import fr.candelaresi.serelina.ui.platform.TokenStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers

/** Un serveur joué par `MockEngine`, comme un `HttpMessageHandler` de test en .NET. [answer] se change en cours de test. */
internal class FakeServer(
    storedToken: String? = null,
    clientName: String? = ApiHeaders.CLIENT_IOS,
    var answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
) {
    val requests = mutableListOf<HttpRequestData>()
    val tokens = MemoryTokenStore(storedToken)
    val client = ApiClient(
        AppPlatform("https://api.example.test", testBuild = true, clientName, tokens, MemorySettings(), FakeDevice()) {
            HttpClient(MockEngine) {
                engine {
                    // Sur le fil de l'appelant : un test ne laisse rien tourner derrière lui, ce qui ferait échouer le suivant.
                    dispatcher = Dispatchers.Unconfined
                    addHandler { request ->
                        requests += request
                        answer(request)
                    }
                }
            }
        },
    )
}

internal class MemoryTokenStore(var token: String? = null) : TokenStore {
    override fun read() = token
    override fun write(token: String) {
        this.token = token
    }
    override fun clear() {
        token = null
    }
}

internal fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
    respond(body, status, headersOf(HttpHeaders.ContentType to listOf("application/json"), ApiHeaders.REQUEST_ID to listOf("req-1")))

internal fun MockRequestHandleScope.error(status: HttpStatusCode, code: String, field: String? = null) =
    json("""{"code":"$code","message":"for developers","field":${field?.let { "\"$it\"" }}}""", status)

internal fun MockRequestHandleScope.unauthenticated() = error(HttpStatusCode.Unauthorized, "UNAUTHENTICATED")

internal fun me(householdId: String = "foyer-1") = MeResponse(
    id = "compte-1",
    displayName = "Camille",
    email = "camille@example.test",
    language = "fr",
    units = "metric",
    isAdmin = false,
    household = MeHousehold(householdId, "Europe/Paris", "parent", emptyList()),
)

internal fun MockRequestHandleScope.me(householdId: String = "foyer-1") =
    json(ApiJson.encodeToString(fr.candelaresi.serelina.ui.api.me(householdId)))

internal fun MockRequestHandleScope.session(token: String?) =
    json(ApiJson.encodeToString(SessionResponse(token, fr.candelaresi.serelina.ui.api.me())))
