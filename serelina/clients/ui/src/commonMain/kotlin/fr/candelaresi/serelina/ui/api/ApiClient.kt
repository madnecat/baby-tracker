package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.platform.AppPlatform
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException

private const val TIMEOUT_MILLIS = 10_000L

/** Une connexion temps réel muette depuis deux fois ce délai est fermée. Sans effet sur le web, qui ne le permet pas. */
private const val PING_MILLIS = 20_000L

/**
 * Le transport commun à tous les appels : adresse, en-têtes, jeton, JSON, et l'échec traduit en [ApiProblem].
 *
 * `HttpClient` est celui de Ktor, l'équivalent de `HttpClient` en .NET ; ce fichier joue le rôle d'un `DelegatingHandler`.
 */
internal class ApiClient(private val platform: AppPlatform) : AutoCloseable {
    private val engine = platform.httpClient()

    @PublishedApi
    internal val http = engine.config {
        // Un refus est une réponse à lire, pas une exception.
        expectSuccess = false
        install(ContentNegotiation) { json(ApiJson) }
        install(HttpTimeout) {
            requestTimeoutMillis = TIMEOUT_MILLIS
            connectTimeoutMillis = TIMEOUT_MILLIS
        }
        install(WebSockets) { pingIntervalMillis = PING_MILLIS }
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

    fun keepToken(token: String?) {
        this.token = token
        if (token == null) platform.tokens.clear() else platform.tokens.write(token)
    }

    suspend inline fun <reified R> get(path: String): ApiResult<R> = call(HttpMethod.Get, path)

    /** `R` est `Unit` pour une réponse sans corps (`202`, `204`). */
    suspend inline fun <reified R> post(path: String): ApiResult<R> = call(HttpMethod.Post, path)

    suspend inline fun <reified B, reified R> post(path: String, body: B): ApiResult<R> = call(HttpMethod.Post, path) { json(body) }

    suspend inline fun <reified B, reified R> put(path: String, body: B): ApiResult<R> = call(HttpMethod.Put, path) { json(body) }

    suspend inline fun <reified B, reified R> patch(path: String, body: B): ApiResult<R> = call(HttpMethod.Patch, path) { json(body) }

    suspend inline fun <reified R> delete(path: String): ApiResult<R> = call(HttpMethod.Delete, path)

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

    fun HttpRequestBuilder.authorize() {
        token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
    }

    inline fun <reified B> HttpRequestBuilder.json(body: B) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    suspend fun <R> send(request: suspend () -> HttpResponse, read: suspend (HttpResponse) -> R): ApiResult<R> {
        val sentToken = token
        val response = attempt(ApiProblem.Unreachable, request).also { if (it is ApiResult.Failure) return it } as ApiResult.Success
        if (response.value.status.isSuccess()) return attempt(ApiProblem.Unreadable) { read(response.value) }

        val refusal = refusal(response.value)
        // Une réponse en retard à l'ancien jeton ne doit pas fermer la session qu'on vient d'ouvrir.
        if (refusal.code == ErrorCode.UNAUTHENTICATED && token == sentToken) onSessionLost()
        return ApiResult.Failure(refusal)
    }

    private suspend fun <T> attempt(problem: ApiProblem, action: suspend () -> T): ApiResult<T> = try {
        ApiResult.Success(action())
    } catch (e: CancellationException) {
        // L'écran s'est fermé pendant l'appel (`OperationCanceledException` en .NET) : à laisser passer. Mais Ktor
        // annule aussi l'appel quand le réseau tombe : alors, nous ne sommes pas annulés, et c'est une panne.
        currentCoroutineContext().ensureActive()
        ApiResult.Failure(problem)
    } catch (_: Throwable) {
        // `Throwable` et pas `Exception` : sur le web, une panne de réseau arrive sous forme de `Error`.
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
