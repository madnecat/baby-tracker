package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.VersionResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json

/** L'API en ligne (docs/v1/architecture.md). */
const val PRODUCTION_API = "https://api-serelina.candelaresi.fr"

/**
 * Les appels à l'API. Un seul pour l'instant : la connexion, les erreurs par code et le temps réel
 * viennent avec C-216 (accès à l'API côté app).
 *
 * `HttpClient` est celui de Ktor, l'équivalent de `HttpClient` en .NET. Ktor choisit tout seul le moteur
 * de la plateforme : OkHttp sur Android, NSURLSession sur iOS, `fetch` sur le web.
 */
internal class SerelinaApi(private val baseUrl: String, private val httpClient: HttpClient = HttpClient()) : AutoCloseable {
    private val http = httpClient.config {
        // Une réponse autre que 2xx lève une exception, comme `EnsureSuccessStatusCode()`.
        expectSuccess = true
        install(ContentNegotiation) { json(ApiJson) }
        install(HttpTimeout) { requestTimeoutMillis = 10_000 }
    }

    /** `GET /v1/version`, sans connexion. `suspend` se lit comme `async` en C#. */
    suspend fun version(): VersionResponse = http.get(baseUrl + ApiPaths.VERSION).body()

    override fun close() {
        http.close()
        // `config` a créé un second client sur le même moteur : il ne s'arrête que quand les deux sont fermés.
        httpClient.close()
    }
}
