package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import io.ktor.client.call.body
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Les minuteurs côté serveur (B-107) : deux au plus, une tétée à la fois, pauses et côtés tenus par le serveur. */
class TimersTest {
    @Test
    fun `une tetee - cote choisi, pause, changer, arreter, puis la qualite (H2_3 a H2_6)`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val feed = client.newEvent(parent, putRequest(lea.id, "breastfeeding", "2026-03-29T01:00:00Z", details = """{"firstSide":"left"}"""))
            assertNull(feed.endedAt)
            assertEquals(details("""{"firstSide":"left","sides":{"left":0,"right":0},"currentSide":"left","sideSince":"2026-03-29T01:00:00Z"}"""), feed.details)

            client.timer(parent, feed.id, "pause", "2026-03-29T01:05:00Z")
            client.timer(parent, feed.id, "resume", "2026-03-29T01:07:00Z")
            client.timer(parent, feed.id, "switchSide", "2026-03-29T01:15:00Z")
            // Un autre téléphone, en retard, demande le côté déjà en cours : rien ne change.
            client.timer(parent, feed.id, "switchSide", "2026-03-29T01:20:00Z", side = "right")
            assertEquals(ErrorCode.VALIDATION_FAILED, client.timer(parent, feed.id, "switchSide", side = "up").errorCode())
            val stopped = client.timer(parent, feed.id, "stop", "2026-03-29T01:27:00Z").body<EventResponse>()
            assertEquals("2026-03-29T01:27:00Z", stopped.endedAt)
            assertEquals(
                details("""{"firstSide":"left","sides":{"left":780,"right":720},"pauses":[{"from":"2026-03-29T01:05:00Z","to":"2026-03-29T01:07:00Z"}]}"""),
                stopped.details,
            )
            assertEquals(ErrorCode.TIMER_NOT_RUNNING, client.timer(parent, feed.id, "stop").errorCode())
            val rated = client.patchEvent(parent, feed.id, PatchEventRequest(details = details("""{"quality":"dozed","afterFeed":"satisfied"}""")))
            assertEquals(200, rated.status.value)
        }
    }

    @Test
    fun `deux minuteurs au plus, jamais deux tetees, et un arret sans heure s'arrete maintenant`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            client.newEvent(parent, putRequest(lea.id, "breastfeeding", details = """{"firstSide":"right"}"""))
            assertEquals(ErrorCode.TIMER_LIMIT_REACHED, client.putEvent(parent, putRequest(lea.id, "breastfeeding", details = """{"firstSide":"left"}""")).errorCode())
            val sleep = client.newEvent(parent, putRequest(lea.id, "sleep", "2026-03-29T01:10:00Z"))
            assertEquals(ErrorCode.TIMER_LIMIT_REACHED, client.putEvent(parent, putRequest(lea.id, "sleep")).errorCode())
            // Une saisie terminée ne compte pas.
            assertEquals(201, client.putEvent(parent, putRequest(lea.id, "sleep", endedAt = "2026-03-29T01:20:00Z")).status.value)
            assertEquals(ErrorCode.VALIDATION_FAILED, client.timer(parent, sleep.id, "pause").errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.timer(parent, sleep.id, "rewind").errorCode())
            assertEquals("2026-03-29T01:30:00Z", client.timer(parent, sleep.id, "stop").body<EventResponse>().endedAt)
        }
    }

    @Test
    fun `deux telephones demarrent en meme temps - un seul minuteur de tetee`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val statuses = coroutineScope {
                (1..4).map {
                    async { client.putEvent(parent, putRequest(lea.id, "breastfeeding", details = """{"firstSide":"left"}""")).status.value }
                }.awaitAll()
            }
            assertEquals(listOf(201, 409, 409, 409), statuses.sorted())
        }
    }
}
