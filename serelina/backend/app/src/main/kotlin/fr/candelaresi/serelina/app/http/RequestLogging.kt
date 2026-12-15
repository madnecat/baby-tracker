package fr.candelaresi.serelina.app.http

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.logging.withAccount
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.call
import io.ktor.server.plugins.callid.callId
import io.ktor.server.request.httpMethod
import io.ktor.server.routing.PathSegmentConstantRouteSelector
import io.ktor.server.routing.PathSegmentOptionalParameterRouteSelector
import io.ktor.server.routing.PathSegmentParameterRouteSelector
import io.ktor.server.routing.PathSegmentTailcardRouteSelector
import io.ktor.server.routing.PathSegmentWildcardRouteSelector
import io.ktor.server.routing.RoutingNode
import io.ktor.server.routing.RoutingRoot
import io.ktor.server.routing.TrailingSlashRouteSelector
import io.ktor.util.AttributeKey
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext
import org.slf4j.MDC

private val MatchedRouteKey = AttributeKey<String>("serelina.matchedRoute")

/** Le compte connecté de la requête (B-103), posé par la vérification de la session : champ `accountId` de `http.request`. */
val RequestAccountKey = AttributeKey<fr.candelaresi.serelina.domain.AccountId>("serelina.accountId")

/**
 * Une ligne `http.request` par requête, et `correlationId` + `version` sur toutes les lignes
 * écrites pendant la requête (logs.md). Remplace le plugin CallLogging de Ktor, qui écrit le chemin
 * réel : ici, seulement le modèle de la route (`/v1/households/{householdId}/events`), jamais le
 * chemin ni la chaîne de requête, qui peut contenir un jeton. Adresse inconnue : `unmatched`.
 */
fun Application.installRequestLogging(version: String) {
    monitor.subscribe(RoutingRoot.RoutingCallStarted) { call ->
        call.attributes.put(MatchedRouteKey, routeTemplate(call.route))
    }

    intercept(ApplicationCallPipeline.Monitoring) {
        val started = System.nanoTime()
        val mdc = mapOf("correlationId" to call.callId, "version" to version).filterValues { it != null }
        withContext(MDCContext(MDC.getCopyOfContextMap().orEmpty() + mdc.mapValues { it.value!! })) {
            try {
                proceed()
            } finally {
                logRequest(call, started)
            }
        }
    }
}

private fun logRequest(call: ApplicationCall, started: Long) {
    val accountId = call.attributes.getOrNull(RequestAccountKey)
    if (accountId != null) withAccount(accountId) { writeRequestLine(call, started) } else writeRequestLine(call, started)
}

private fun writeRequestLine(call: ApplicationCall, started: Long) {
    AppLog.info(
        LogEvent.HTTP_REQUEST,
        LogField.METHOD to call.request.httpMethod.value,
        LogField.ROUTE to (call.attributes.getOrNull(MatchedRouteKey) ?: "unmatched"),
        LogField.STATUS to call.response.status()?.value,
        LogField.DURATION_MS to (System.nanoTime() - started) / 1_000_000,
    )
}

/** Le modèle d'une route, construit à partir de ses sélecteurs de chemin (jamais des valeurs reçues). */
internal fun routeTemplate(node: RoutingNode): String {
    val segments = generateSequence(node) { it.parent }.toList().asReversed().mapNotNull { n ->
        when (val s = n.selector) {
            is PathSegmentConstantRouteSelector -> s.value
            is PathSegmentParameterRouteSelector -> "{${s.name}}"
            is PathSegmentOptionalParameterRouteSelector -> "{${s.name}?}"
            is PathSegmentWildcardRouteSelector -> "*"
            is PathSegmentTailcardRouteSelector -> "{...}"
            is TrailingSlashRouteSelector -> ""
            else -> null
        }
    }
    return "/" + segments.filter { it.isNotEmpty() }.joinToString("/")
}
