package fr.candelaresi.serelina.app.announcement

import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.admin.adminGet
import fr.candelaresi.serelina.app.admin.administrator
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.AdminAnnouncementResponse
import fr.candelaresi.serelina.contract.AnnouncementResponse
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.PublicAnnouncement
import fr.candelaresi.serelina.contract.PublishAnnouncementRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** L'annonce (B-114, H10.18) : publiée par l'administration, lue sans connexion. */
class AnnouncementTest {
    private suspend fun HttpClient.current(language: String? = null): PublicAnnouncement? =
        get(ApiPaths.ANNOUNCEMENT + language?.let { "?language=$it" }.orEmpty()).body<AnnouncementResponse>().announcement

    private suspend fun HttpClient.publish(admin: Someone, request: PublishAnnouncementRequest): HttpResponse =
        put(ApiPaths.ADMIN_ANNOUNCEMENT) { withBearer(admin.token); setBody(request) }

    private suspend fun HttpClient.withdraw(admin: Someone): Int =
        delete(ApiPaths.ADMIN_ANNOUNCEMENT) { withBearer(admin.token) }.status.value

    @Test
    fun `visible du debut a la fin, dans la langue demandee, une seule a la fois`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            client.withdraw(admin)
            assertNull(client.current())

            val planned = PublishAnnouncementRequest(
                text = mapOf("fr" to "  Maintenance dimanche ", "en" to "Maintenance on Sunday"),
                startsAt = "2026-03-29T02:00:00Z",
                endsAt = "2026-03-29T03:00:00Z",
            )
            assertEquals(200, client.publish(admin, planned).status.value)
            assertNull(client.current(), "pas encore commencée")
            val seen = assertNotNull(client.adminGet(admin, ApiPaths.ADMIN_ANNOUNCEMENT).body<AdminAnnouncementResponse>().announcement)
            assertEquals(false, seen.visible)
            assertEquals("Maintenance dimanche", seen.text["fr"])

            clock.advance(Duration.ofMinutes(30))
            assertEquals(PublicAnnouncement(seen.id, "Maintenance dimanche", "2026-03-29T03:00:00Z"), client.current("fr"))
            assertEquals("Maintenance on Sunday", client.current()?.text)
            clock.advance(Duration.ofHours(1))
            assertNull(client.current("fr"), "terminée")

            // Une langue sans texte montre l'autre (comme la 0.20) ; sans dates : tout de suite, jusqu'au retrait.
            client.publish(admin, PublishAnnouncementRequest(text = mapOf("fr" to "Nouvelle version", "en" to " ")))
            val second = assertNotNull(client.current("en"))
            assertEquals("Nouvelle version" to null, second.text to second.endsAt)
            assertNotEquals(seen.id, second.id)
            assertEquals(204, client.withdraw(admin))
            assertEquals(204, client.withdraw(admin))
            assertNull(client.current("fr"))
        }
    }

    @Test
    fun `annonces refusees`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            val refused = listOf(
                PublishAnnouncementRequest(),
                PublishAnnouncementRequest(text = mapOf("fr" to " ")),
                PublishAnnouncementRequest(text = mapOf("de" to "Wartung")),
                PublishAnnouncementRequest(text = mapOf("fr" to "Dimanche"), startsAt = "dimanche"),
                PublishAnnouncementRequest(text = mapOf("fr" to "Dimanche"), endsAt = "2026-03-28T00:00:00Z"),
            )
            for (request in refused) assertEquals(ErrorCode.VALIDATION_FAILED, client.publish(admin, request).errorCode(), "$request")
            assertEquals(ErrorCode.VALIDATION_FAILED, client.get("${ApiPaths.ANNOUNCEMENT}?language=de").errorCode())
        }
    }
}
