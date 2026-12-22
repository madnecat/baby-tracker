package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.LiveNotice
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.withTimeout
import kotlin.test.assertEquals

// Outils des tests du temps réel (B-107).

internal fun livePath(householdId: String) = ApiPaths.HOUSEHOLD_LIVE.replace("{householdId}", householdId)

/**
 * Le moteur de test de Ktor ne passe pas le port d'une adresse `ws://` : une connexion WebSocket y arrive
 * toujours sur le port 80. Ces tests mettent donc l'API sur le port 80 (en prod, le routage par port ne change pas).
 */
internal const val LIVE_PORT = 80

internal fun liveDeps(mailbox: InMemoryEmailSender) = testDeps(mailbox = mailbox, httpPort = LIVE_PORT)

internal fun ApplicationTestBuilder.wsClient(): HttpClient = createClient { install(WebSockets) }

/** Une connexion branchée : le premier message dit qu'elle reçoit les avis (l'app recharge à ce moment). */
internal suspend fun HttpClient.live(who: Someone): DefaultClientWebSocketSession =
    webSocketSession("ws://localhost:$LIVE_PORT${livePath(who.householdId)}") { withBearer(who.token) }.also {
        assertEquals(LiveNotice("ready"), it.nextNotice())
    }

internal suspend fun DefaultClientWebSocketSession.nextNotice(): LiveNotice = withTimeout(10_000) {
    while (true) {
        val frame = incoming.receive()
        if (frame is Frame.Text) return@withTimeout ApiJson.decodeFromString(LiveNotice.serializer(), frame.readText())
    }
    @Suppress("UNREACHABLE_CODE")
    error("unreachable")
}

internal fun DefaultClientWebSocketSession.isActiveSession(): Boolean = !closeReason.isCompleted

/** Le code de fermeture, une fois la connexion fermée par le serveur. */
internal suspend fun DefaultClientWebSocketSession.closeCode(): Short? = withTimeout(10_000) { closeReason.await() }?.code
