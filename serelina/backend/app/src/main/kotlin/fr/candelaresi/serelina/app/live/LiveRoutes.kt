package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.contract.LiveKind
import io.ktor.http.HttpMethod
import io.ktor.server.application.createRouteScopedPlugin
import io.ktor.server.routing.Route
import io.ktor.server.routing.route
import io.ktor.server.websocket.DefaultWebSocketServerSession
import io.ktor.server.websocket.webSocket
import io.ktor.util.AttributeKey
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.TimeSource

private val AdmittedKey = AttributeKey<LiveConnection>("LiveConnection")

/**
 * `GET /v1/households/{householdId}/live` (B-107 ; api.md « Temps réel ») : une connexion WebSocket par app
 * ouverte. Le serveur n'envoie que des avis (`LiveNotice`), jamais de données ; ce que l'app envoie est ignoré.
 *
 * Fermetures : `1008` (droits changés : déconnexion, blocage, retrait, rôle) — l'app se reconnecte et voit
 * pourquoi en HTTP ; `1013` (avis manqués : pod qui a perdu la base, app trop lente) — l'app se reconnecte et
 * recharge son écran.
 */
fun Route.liveRoutes(live: LiveService, hub: LiveHub, recheckEvery: Duration) {
    route(ApiPaths.HOUSEHOLD_LIVE, HttpMethod.Get) {
        // Avant l'ouverture : les refus sont des réponses HTTP ordinaires (401, 403, 404, 429, 503), pas une connexion fermée.
        install(
            createRouteScopedPlugin("LiveAdmission") {
                onCall { call ->
                    val connection = live.admit(call)
                    // Pod qui démarre ou a perdu la base : l'app réessaie, plutôt que d'attendre des avis qui ne viendront pas.
                    if (!hub.isListening) throw ApiException(ErrorCode.SERVICE_UNAVAILABLE, "Live updates are starting, try again")
                    if (hub.isFull(connection.accountId)) throw ApiException(ErrorCode.TOO_MANY_ATTEMPTS, "Too many live connections for this account")
                    call.attributes.put(AdmittedKey, connection)
                }
            },
        )
        webSocket {
            val connection = call.attributes[AdmittedKey]
            if (!hub.register(connection)) {
                // Plusieurs ouvertures au même instant ont passé la vérification d'avant : la place est prise.
                close(CloseReason(CloseReason.Codes.TRY_AGAIN_LATER, "too many connections"))
                return@webSocket
            }
            try {
                // Branchée : les avis arrivent à partir d'ici. L'app (re)charge son écran à ce message, pas à
                // l'ouverture, pour ne rien manquer entre les deux.
                send(noticeFrame(LiveNotice(LiveKind.READY)))
                serve(connection, live, recheckEvery)
            } finally {
                hub.unregister(connection)
            }
        }
        // Un simple GET (sans demande de WebSocket) passe aussi par la vérification ci-dessus, puis est refusé.
        handle { throw ApiException(ErrorCode.VALIDATION_FAILED, "Open this address as a WebSocket") }
    }
}

private suspend fun DefaultWebSocketServerSession.serve(connection: LiveConnection, live: LiveService, recheckEvery: Duration) {
    // Ce que l'app envoie est lu et ignoré ; quand elle part, la file se ferme et la boucle s'arrête.
    val reader = launch { incoming.consumeEach { } }
    reader.invokeOnCompletion { connection.queue.close() }
    var lastCheck = TimeSource.Monotonic.markNow()
    while (true) {
        val wait = (recheckEvery - lastCheck.elapsedNow()).coerceAtLeast(Duration.ZERO)
        val next = withTimeoutOrNull(wait) { connection.queue.receiveCatching() }
        if (next != null && next.isClosed) {
            if (reader.isActive) close(CloseReason(CloseReason.Codes.TRY_AGAIN_LATER, "reload"))
            break
        }
        val message = next?.getOrThrow()
        if (message is LiveMessage.Notice) send(noticeFrame(message.notice))
        // Revérifié sur demande (droits changés), et au moins toutes les [recheckEvery] (session expirée, compte bloqué).
        if (message == null || message == LiveMessage.Recheck || lastCheck.elapsedNow() >= recheckEvery) {
            val allowed = try {
                blocking { live.stillAllowed(connection) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Base injoignable : on ne sait pas, l'app se reconnecte plus tard.
                AppLog.error(LogEvent.LIVE_RECHECK_FAILED, e)
                close(CloseReason(CloseReason.Codes.TRY_AGAIN_LATER, "reload"))
                break
            }
            if (!allowed) {
                close(CloseReason(CloseReason.Codes.VIOLATED_POLICY, "access changed"))
                break
            }
            lastCheck = TimeSource.Monotonic.markNow()
        }
    }
    reader.cancel()
}

/** Un avis, tel que l'app le reçoit : un message texte en JSON. */
private fun noticeFrame(notice: LiveNotice): Frame = Frame.Text(ApiJson.encodeToString(LiveNotice.serializer(), notice))
