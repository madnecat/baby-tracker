package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.API_PORT
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.testing.ApplicationTestBuilder
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals

// Outils des tests de comptes et de connexion (B-103). Données fictives : adresses en @example.test.

/** La version des textes acceptés par les comptes de test. */
const val CONSENT_VERSION = "2027-01-01"

/** Le mot de passe fictif des comptes de test. */
const val PASSWORD = "mot-de-passe-fictif-1"

private val ipCounter = AtomicInteger(1)

/**
 * Le client des tests : JSON, l'en-tête `X-Requested-With`, et une adresse IP fictive propre à ce client
 * (`CF-Connecting-IP`, cru parce que le test vient de la boucle locale ; un /64 IPv6 de documentation par client) : les compteurs de tentatives
 * d'un test ne gênent pas les autres, qui partagent la même base.
 */
fun ApplicationTestBuilder.authClient(
    ip: String = "2001:db8:${Integer.toHexString(ipCounter.getAndIncrement())}::1",
    port: Int = API_PORT,
): HttpClient = createClient {
    install(ContentNegotiation) { json(ApiJson) }
    defaultRequest {
        url("http://localhost:$port")
        header(ApiHeaders.REQUESTED_WITH, ApiHeaders.REQUESTED_WITH_VALUE)
        header("CF-Connecting-IP", ip)
        contentType(ContentType.Application.Json)
    }
}

/** Une adresse fictive jamais utilisée par un autre test. */
fun uniqueEmail(prefix: String = "parent"): String = "$prefix.${UUID.randomUUID().toString().take(12)}@example.test"

fun signupRequest(email: String, password: String = PASSWORD, displayName: String = "Alix", language: String = "fr") =
    SignupRequest(
        displayName = displayName,
        email = email,
        password = password,
        language = language,
        healthConsent = true,
        termsAccepted = true,
        consentVersion = CONSENT_VERSION,
    )

suspend fun HttpClient.signup(request: SignupRequest): HttpResponse = post(ApiPaths.AUTH_SIGNUP) { setBody(request) }

/** Inscription puis clic sur le lien reçu : un compte confirmé et connecté. Renvoie la réponse du lien. */
suspend fun HttpClient.signupAndVerify(
    mailbox: InMemoryEmailSender,
    email: String,
    app: Boolean = false,
    timezone: String = "Europe/Paris",
): HttpResponse {
    assertEquals(202, signup(signupRequest(email)).status.value)
    mailbox.awaitEmail(email)
    val token = mailbox.lastTokenFor(email)
    val response = post(ApiPaths.AUTH_VERIFY_EMAIL) {
        if (app) header(ApiHeaders.CLIENT, ApiHeaders.CLIENT_ANDROID)
        setBody(VerifyEmailRequest(token = token, timezone = timezone, password = PASSWORD))
    }
    assertEquals(200, response.status.value, "lien de confirmation")
    return response
}

/** Le jeton de session d'une app (réponse avec `X-Client`). */
suspend fun HttpResponse.appToken(): String = checkNotNull(body<SessionResponse>().token)

/** La valeur du cookie de session posé par la réponse (web). */
fun HttpResponse.sessionCookie(): String =
    headers.getAll(HttpHeaders.SetCookie).orEmpty()
        .single { it.startsWith("${ApiHeaders.SESSION_COOKIE}=") }
        .substringAfter("=").substringBefore(";")

suspend fun HttpResponse.errorCode(): ErrorCode = body<ApiError>().code

/** Les en-têtes d'une requête authentifiée par cookie (web). */
fun io.ktor.client.request.HttpRequestBuilder.withCookie(token: String) {
    header(HttpHeaders.Cookie, "${ApiHeaders.SESSION_COOKIE}=$token")
}

fun io.ktor.client.request.HttpRequestBuilder.withBearer(token: String) {
    header(HttpHeaders.Authorization, "Bearer $token")
}
