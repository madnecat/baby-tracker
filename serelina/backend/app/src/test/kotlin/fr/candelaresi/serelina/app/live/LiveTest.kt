package fr.candelaresi.serelina.app.live

import fr.candelaresi.serelina.app.account.deleteMe
import fr.candelaresi.serelina.app.admin.adminBlock
import fr.candelaresi.serelina.app.admin.administrator
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.event.timer
import fr.candelaresi.serelina.app.household.changeRole
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.LiveNotice
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.websocket.CloseReason
import kotlin.test.Test
import kotlin.test.assertEquals

/** Le temps réel (B-107 ; api.md « Temps réel ») : avis seulement, aidant limité aux enfants, foyers séparés, fermeture. */
class LiveTest {
    @Test
    fun `un parent et un aidant recoivent l'avis d'une saisie d'enfant, seul le parent celui d'une fiche adulte`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(liveDeps(mailbox)) {
            val client = authClient(port = LIVE_PORT)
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
        serelinaTest(liveDeps(mailbox)) {
            val client = authClient(port = LIVE_PORT)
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
        serelinaTest(liveDeps(mailbox)) {
            val client = authClient(port = LIVE_PORT)
            val parent = client.someone(mailbox, "Alix")
            val other = client.join(parent, client.someone(mailbox, "Sam"), "parent")
            val ws = wsClient()
            val otherLive = ws.live(other)
            assertEquals(204, client.changeRole(parent, other.accountId, "caregiver").status.value)
            assertEquals(CloseReason.Codes.VIOLATED_POLICY.code, otherLive.closeCode())

            val parentLive = ws.live(parent)
            client.post(ApiPaths.AUTH_LOGOUT) { withBearer(parent.token) }
            assertEquals(CloseReason.Codes.VIOLATED_POLICY.code, parentLive.closeCode())
        }
    }

    @Test
    fun `supprimer le compte du dernier parent ferme sa connexion et celle de l'aidant`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(liveDeps(mailbox)) {
            val client = authClient(port = LIVE_PORT)
            val parent = client.someone(mailbox, "Alix")
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            val ws = wsClient()
            val lives = listOf(ws.live(parent), ws.live(nanny))
            assertEquals(204, client.deleteMe(parent).status.value)
            for (live in lives) {
                assertEquals(CloseReason.Codes.VIOLATED_POLICY.code, live.closeCode())
            }
        }
    }

    @Test
    fun `une saisie d'un foyer n'arrive jamais dans un autre`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(liveDeps(mailbox)) {
            val client = authClient(port = LIVE_PORT)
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
    fun `bloquer un compte ferme sa connexion`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(liveDeps(mailbox)) {
            val client = authClient(port = LIVE_PORT)
            val admin = client.administrator(mailbox)
            val parent = client.someone(mailbox, "Alix")
            val live = wsClient().live(parent)
            assertEquals(204, client.adminBlock(admin, parent.accountId).status.value)
            assertEquals(CloseReason.Codes.VIOLATED_POLICY.code, live.closeCode())
        }
    }
}
