package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.WEB_ORIGIN
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.auth.withCookie
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Qui peut ouvrir une connexion du temps réel (B-107, B-114) : session, foyer, origine, plafond. */
class LiveAdmissionTest {
    @Test
    fun `refus avant l'ouverture - sans session, autre foyer, cookie d'une autre origine`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(liveDeps(mailbox)) {
            val client = authClient(port = LIVE_PORT)
            val parent = client.someone(mailbox, "Alix")
            val other = client.someone(mailbox, "Noa")
            val path = livePath(parent.householdId)
            // Le refus est une réponse HTTP ordinaire, avant toute ouverture (la vérification passe avant la route WebSocket).
            assertEquals(ErrorCode.UNAUTHENTICATED, client.get(path) { header(HttpHeaders.Origin, WEB_ORIGIN) }.errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.get(path) { withBearer(other.token) }.errorCode())
            // Avec le cookie (le web) : seulement depuis le site de Serelina.
            // Une autre origine est déjà refusée par CORS (403 sans corps) ; sans origine, par le temps réel.
            assertEquals(403, client.get(path) { withCookie(parent.token); header(HttpHeaders.Origin, "https://evil.example") }.status.value)
            assertEquals(ErrorCode.ORIGIN_NOT_ALLOWED, client.get(path) { withCookie(parent.token) }.errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.get(path) { withBearer(parent.token) }.errorCode())
            val ok = wsClient().webSocketSession("ws://localhost:$LIVE_PORT$path") {
                withCookie(parent.token)
                header(HttpHeaders.Origin, WEB_ORIGIN)
                header(ApiHeaders.CLIENT, "web")
            }
            assertTrue(ok.isActiveSession())
        }
    }

    @Test
    fun `au plus vingt connexions par compte`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(liveDeps(mailbox)) {
            val client = authClient(port = LIVE_PORT)
            val parent = client.someone(mailbox, "Alix")
            val ws = wsClient()
            val lives = List(LiveHub.MAX_PER_ACCOUNT) { ws.live(parent) }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, client.get(livePath(parent.householdId)) { withBearer(parent.token) }.errorCode())
            assertTrue(lives.all { it.isActiveSession() })
        }
    }
}
