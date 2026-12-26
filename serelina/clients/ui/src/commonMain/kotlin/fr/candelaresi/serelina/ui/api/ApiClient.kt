package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.platform.AppPlatform
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

private const val TIMEOUT_MILLIS = 10_000L

/** Un fichier entier : le serveur le compose, puis il voyage. */
private const val DOWNLOAD_TIMEOUT_MILLIS = 60_000L

/** Vérifie à ce rythme que la connexion temps réel vit encore. Android le règle à part ; le web ne le permet pas. */
internal const val LIVE_PING_MILLIS = 20_000L

/**
 * Le transport commun à tous les appels : adresse, en-têtes, jeton, JSON, et l'échec traduit en [ApiProblem].
 *
 * `HttpClient` est celui de Ktor, l'équivalent de `HttpClient` en .NET ; cette classe est un client typé (`AddHttpClient<T>`).
 */
internal class ApiClient(private val platform: AppPlatform) : AutoCloseable {
    private val engine = platform.httpClient()

    private val http = engine.config {
        // Un refus est une réponse à lire, pas une exception.
        expectSuccess = false
        install(ContentNegotiation) { json(ApiJson) }
        install(HttpTimeout) {
            requestTimeoutMillis = TIMEOUT_MILLIS
            connectTimeoutMillis = TIMEOUT_MILLIS
        }
        install(WebSockets) { pingIntervalMillis = LIVE_PING_MILLIS }
        defaultRequest {
            url(platform.apiBaseUrl)
            // Exigé sur les écritures ; sur une lecture, il ne change rien (api.md, « Authentification »).
            header(ApiHeaders.REQUESTED_WITH, ApiHeaders.REQUESTED_WITH_VALUE)
            platform.clientName?.let { header(ApiHeaders.CLIENT, it) }
        }
    }

    /** Le jeton de la session ouverte, ou `null`. Toujours `null` sur le web, où le navigateur joint le cookie. */
    var token: String? = platform.tokens.read()
        private set

    /** Prévenu quand le serveur ne reconnaît plus la session. */
    var onSessionLost: () -> Unit = {}

    /** Change à chaque connexion et déconnexion : une réponse demandée avant ne compte plus. Le jeton n'y suffit pas, le web n'en a pas. */
    var sessionNumber = 0
        private set

    fun keepToken(token: String?) {
        sessionNumber++
        when {
            token != null -> platform.tokens.write(token)
            // Sans jeton en main, celui du coffre n'a peut-être pas pu être lu cette fois-ci : ne pas le perdre.
            this.token != null -> platform.tokens.clear()
        }
        this.token = token
    }

    suspend inline fun <reified R> get(path: String): ApiResult<R> = call(HttpMethod.Get, path)

    /** `R` est `Unit` pour une réponse sans corps (`202`, `204`). */
    suspend inline fun <reified R> post(path: String): ApiResult<R> = call(HttpMethod.Post, path)

    suspend inline fun <reified B, reified R> post(path: String, body: B): ApiResult<R> = call(HttpMethod.Post, path) { json(body) }

    suspend inline fun <reified B, reified R> put(path: String, body: B): ApiResult<R> = call(HttpMethod.Put, path) { json(body) }

    suspend inline fun <reified B, reified R> patch(path: String, body: B): ApiResult<R> = call(HttpMethod.Patch, path) { json(body) }

    suspend inline fun <reified R> delete(path: String): ApiResult<R> = call(HttpMethod.Delete, path)

    suspend fun download(path: String): ApiResult<ByteArray> =
        call(HttpMethod.Get, path) { 
            timeout {
                requestTimeoutMillis = DOWNLOAD_TIMEOUT_MILLIS
                // Le serveur compose tout le fichier avant le premier octet : Android n'attendrait que 10 secondes.
                socketTimeoutMillis = DOWNLOAD_TIMEOUT_MILLIS
            }
        }

    suspend inline fun <reified R> call(
        method: HttpMethod,
        path: String,
        crossinline configure: HttpRequestBuilder.() -> Unit = {},
    ): ApiResult<R> = send(
        request = {
            http.request(path) {
                this.method = method
                authorize()
                configure()
            }
        },
        read = { it.body<R>() },
    )

    /** Ouvre une connexion WebSocket et la ferme à la fin de [use]. Lève une exception si elle ne s'ouvre pas ou casse. */
    suspend fun webSocket(path: String, use: suspend DefaultClientWebSocketSession.() -> Unit) {
        // http devient ws, https devient wss.
        http.webSocket(platform.apiBaseUrl.replaceFirst("http", "ws") + path, request = { authorize() }, block = use)
    }

    private fun HttpRequestBuilder.authorize() {
        token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
    }

    private inline fun <reified B> HttpRequestBuilder.json(body: B) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    private suspend fun <R> send(request: suspend () -> HttpResponse, read: suspend (HttpResponse) -> R): ApiResult<R> {
        val askedIn = sessionNumber
        val response = when (val answer = attempt(ApiProblem.Unreachable, request)) {
            is ApiResult.Success -> answer.value
            is ApiResult.Failure -> return answer
        }
        if (response.status.isSuccess()) return attempt(ApiProblem.Unreadable) { read(response) }

        val refusal = when (val body = attempt(ApiProblem.Unreachable) { refusal(response) }) {
            is ApiResult.Success -> body.value
            is ApiResult.Failure -> return body
        }
        if (refusal.code == ErrorCode.UNAUTHENTICATED && askedIn == sessionNumber) onSessionLost()
        return ApiResult.Failure(refusal)
    }

    private suspend fun <T> attempt(problem: ApiProblem, action: suspend () -> T): ApiResult<T> =
        catchingFailures({ ApiResult.Success(action()) }) {
            platform.trace(it)
            ApiResult.Failure(problem)
        }

    override fun close() {
        http.close()
        // `config` a créé un second client sur le même moteur : il ne s'arrête que quand les deux sont fermés.
        engine.close()
    }
}

/** Le corps d'une erreur, lu sans exiger de code connu : un serveur plus récent peut en envoyer un nouveau. */
@Serializable
private data class ErrorBody(val code: String? = null, val field: String? = null)

private suspend fun refusal(response: HttpResponse): ApiProblem.Refused {
    val body = try {
        ApiJson.decodeFromString<ErrorBody>(response.bodyAsText())
    } catch (_: SerializationException) {
        // Une page d'erreur de Cloudflare, par exemple.
        ErrorBody()
    }
    return ApiProblem.Refused(
        code = ErrorCode.entries.find { it.name == body.code },
        status = response.status.value,
        field = body.field,
        requestId = response.headers[ApiHeaders.REQUEST_ID],
    )
}
