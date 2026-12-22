package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.WEB_ORIGIN
import fr.candelaresi.serelina.app.account.deleteMe
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.auth.withCookie
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.event.timer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.changeRole
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.LiveNotice
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Le temps réel (B-107 ; api.md « Temps réel ») : avis seulement, aidant limité aux enfants, origine, fermeture. */
class LiveTest {
    private fun livePath(householdId: String) = ApiPaths.HOUSEHOLD_LIVE.replace("{householdId}", householdId)

    /**
     * Le moteur de test de Ktor ne passe pas le port d'une adresse `ws://` : une connexion WebSocket y arrive
     * toujours sur le port 80. Ces tests mettent donc l'API sur le port 80 (en prod, le routage par port ne change pas).
     */
    private val port = 80

    private fun deps(mailbox: InMemoryEmailSender) = testDeps(mailbox = mailbox, httpPort = port)

    private fun ApplicationTestBuilder.wsClient(): HttpClient = createClient { install(WebSockets) }

    /** Une connexion branchée : le premier message dit qu'elle reçoit les avis (l'app recharge à ce moment). */
    private suspend fun HttpClient.live(who: Someone): DefaultClientWebSocketSession =
        webSocketSession("ws://localhost:$port${livePath(who.householdId)}") { withBearer(who.token) }.also {
            assertEquals(LiveNotice("ready"), it.nextNotice())
        }

    private suspend fun DefaultClientWebSocketSession.nextNotice(): LiveNotice = withTimeout(10_000) {
        while (true) {
            val frame = incoming.receive()
            if (frame is Frame.Text) return@withTimeout ApiJson.decodeFromString(LiveNotice.serializer(), frame.readText())
        }
        @Suppress("UNREACHABLE_CODE")
        error("unreachable")
    }

    @Test
    fun `un parent et un aidant recoivent l'avis d'une saisie d'enfant, seul le parent celui d'une fiche adulte`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(deps(mailbox)) {
            val client = authClient(port = port)
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }
            val ws = wsClient()
            val parentLive = ws.live(parent)
            val nannyLive = ws.live(nanny)

            val temp = client.newEvent(parent, putRequest(adult.id, "temperature", details = """{"tenthsC":378}"""))
            val sleep = client.newEvent(nanny, putRequest(lea.id, "sleep"))
            assertEquals(LiveNotice("event", adult.id, temp.id), parentLive.nextNotice())
            assertEquals(LiveNotice("event", lea.id, sleep.id), parentLive.nextNotice())
            // L'aidant ne reçoit pas l'avis de la fiche adulte : le premier qu'il voit est celui du sommeil.
            assertEquals(LiveNotice("event", lea.id, sleep.id), nannyLive.nextNotice())
            client.timer(parent, sleep.id, "stop")
            assertEquals(LiveNotice("event", lea.id, sleep.id), parentLive.nextNotice())
            assertEquals(LiveNotice("event", lea.id, sleep.id), nannyLive.nextNotice())
            // Un enfant ajouté : les deux rechargent /me.
            client.newChild(parent)
            assertEquals(LiveNotice("household"), parentLive.nextNotice())
            assertEquals(LiveNotice("household"), nannyLive.nextNotice())
        }
    }

    @Test
    fun `l'avis d'une mesure de croissance ne va qu'aux parents`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(deps(mailbox)) {
            val client = authClient(port = port)
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            client.setFeature(parent, lea.id, "growth", true)
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            val ws = wsClient()
            val parentLive = ws.live(parent)
            val nannyLive = ws.live(nanny)

            val path = ApiPaths.HOUSEHOLD_PERSON_GROWTH.replace("{householdId}", parent.householdId).replace("{personId}", lea.id)
            val added = client.post(path) { withBearer(parent.token); setBody(GrowthMeasurementRequest(measuredOn = "2026-03-01", weightG = 4_850)) }
            assertEquals(201, added.status.value)
            assertEquals(LiveNotice("growth", lea.id), parentLive.nextNotice())
            // L'aidant ne reçoit pas l'avis de la croissance : le premier qu'il voit est celui du sommeil.
            val sleep = client.newEvent(parent, putRequest(lea.id, "sleep"))
            assertEquals(LiveNotice("event", lea.id, sleep.id), nannyLive.nextNotice())
        }
    }

    @Test
    fun `la connexion se ferme a la deconnexion et quand le role change`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(deps(mailbox)) {
            val client = authClient(port = port)
            val parent = client.someone(mailbox, "Alix")
            val other = client.join(parent, client.someone(mailbox, "Sam"), "parent")
            val ws = wsClient()
            val otherLive = ws.live(other)
            assertEquals(204, client.changeRole(parent, other.accountId, "caregiver").status.value)
            assertEquals(CloseReason.Codes.VIOLATED_POLICY.code, withTimeout(10_000) { otherLive.closeReason.await() }?.code)

            val parentLive = ws.live(parent)
            client.post(ApiPaths.AUTH_LOGOUT) { withBearer(parent.token) }
            assertEquals(CloseReason.Codes.VIOLATED_POLICY.code, withTimeout(10_000) { parentLive.closeReason.await() }?.code)
        }
    }

    @Test
    fun `supprimer le compte du dernier parent ferme sa connexion et celle de l'aidant`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(deps(mailbox)) {
            val client = authClient(port = port)
            val parent = client.someone(mailbox, "Alix")
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            val ws = wsClient()
            val lives = listOf(ws.live(parent), ws.live(nanny))
            assertEquals(204, client.deleteMe(parent).status.value)
            for (live in lives) {
                assertEquals(CloseReason.Codes.VIOLATED_POLICY.code, withTimeout(10_000) { live.closeReason.await() }?.code)
            }
        }
    }

    @Test
    fun `refus avant l'ouverture - sans session, autre foyer, cookie d'une autre origine`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(deps(mailbox)) {
            val client = authClient(port = port)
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
            val ok = wsClient().webSocketSession("ws://localhost:$port$path") {
                withCookie(parent.token)
                header(HttpHeaders.Origin, WEB_ORIGIN)
                header(ApiHeaders.CLIENT, "web")
            }
            assertTrue(ok.isActiveSession())
        }
    }

    @Test
    fun `une saisie d'un foyer n'arrive jamais dans un autre`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(deps(mailbox)) {
            val client = authClient(port = port)
            val alix = client.someone(mailbox, "Alix")
            val noa = client.someone(mailbox, "Noa")
            val lea = client.newChild(alix)
            val sam = client.newChild(noa)
            val noaLive = wsClient().live(noa)
            client.newEvent(alix, putRequest(lea.id, "sleep"))
            val own = client.newEvent(noa, putRequest(sam.id, "sleep"))
            // Les avis arrivent dans l'ordre : si celui d'Alix passait, il serait le premier.
            assertEquals(LiveNotice("event", sam.id, own.id), noaLive.nextNotice())
        }
    }

    @Test
    fun `au plus dix connexions par session`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(deps(mailbox)) {
            val client = authClient(port = port)
            val parent = client.someone(mailbox, "Alix")
            val ws = wsClient()
            val lives = List(LiveHub.MAX_PER_SESSION) { ws.live(parent) }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, client.get(livePath(parent.householdId)) { withBearer(parent.token) }.errorCode())
            assertTrue(lives.all { it.isActiveSession() })
        }
    }

    private fun DefaultClientWebSocketSession.isActiveSession(): Boolean = !closeReason.isCompleted
}
