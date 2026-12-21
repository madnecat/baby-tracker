package fr.candelaresi.serelina.app.http

import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.server.application.Application
import io.ktor.server.application.createApplicationPlugin
import io.ktor.server.application.install
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.request.httpMethod
import java.net.URI

/**
 * Protection contre les requêtes forgées (api.md, « Authentification ») : toute requête autre que
 * GET, HEAD et OPTIONS exige `X-Requested-With: serelina`, connexion et inscription comprises, avec
 * un cookie comme avec un jeton. Seul le web autorisé par CORS peut envoyer cet en-tête.
 */
val ClientHeaderCheck = createApplicationPlugin("ClientHeaderCheck") {
    onCall { call ->
        val method = call.request.httpMethod
        if (method in SAFE_METHODS) return@onCall
        if (call.request.headers[ApiHeaders.REQUESTED_WITH] != ApiHeaders.REQUESTED_WITH_VALUE) {
            call.respondError(ErrorCode.CLIENT_HEADER_MISSING, "Header ${ApiHeaders.REQUESTED_WITH}: ${ApiHeaders.REQUESTED_WITH_VALUE} is required")
        }
    }
}

private val SAFE_METHODS = setOf(HttpMethod.Get, HttpMethod.Head, HttpMethod.Options)

/** CORS : une seule origine, exacte (l'app web), avec les cookies. */
fun Application.installCors(webOrigin: String) {
    val origin = URI(webOrigin)
    install(CORS) {
        allowHost(origin.authority, schemes = listOf(origin.scheme))
        allowCredentials = true
        allowMethod(HttpMethod.Put)
        allowMethod(HttpMethod.Patch)
        allowMethod(HttpMethod.Delete)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
        allowHeader(ApiHeaders.REQUESTED_WITH)
        exposeHeader(ApiHeaders.REQUEST_ID)
        // Le nom du fichier d'un export (B-113), que le JavaScript du web ne lirait pas sans ça.
        exposeHeader(HttpHeaders.ContentDisposition)
    }
}

/** En-têtes de sécurité de toutes les réponses de l'API (comme securityHeaders.js de la 0.20). */
val SecurityHeaders = createApplicationPlugin("SecurityHeaders") {
    onCall { call ->
        call.response.headers.append("X-Content-Type-Options", "nosniff")
        call.response.headers.append("Referrer-Policy", "no-referrer")
        call.response.headers.append("X-Frame-Options", "DENY")
        call.response.headers.append(HttpHeaders.CacheControl, "no-store")
    }
}

fun Application.installRequestProtection(webOrigin: String) {
    install(SecurityHeaders)
    installCors(webOrigin)
    install(ClientHeaderCheck)
}
