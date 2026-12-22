package fr.candelaresi.serelina.domain.announcement

import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class AnnouncementTest {
    private val now = Instant.parse("2026-03-10T12:00:00Z")

    private fun refusedField(text: Map<String, String> = mapOf("fr" to "Dimanche"), startsAt: Instant? = null, endsAt: Instant? = null) =
        assertIs<AnnouncementResult.Invalid>(Announcement.publish(text, startsAt, endsAt, now)).field

    @Test
    fun `visible du debut compris a la fin exclue`() {
        val end = now.plusSeconds(60)
        val a = assertIs<AnnouncementResult.Valid>(Announcement.publish(mapOf("fr" to "Dimanche"), null, end, now)).announcement
        assertFalse(a.isVisibleAt(now.minusSeconds(1)))
        assertTrue(a.isVisibleAt(now))
        assertFalse(a.isVisibleAt(end))
        assertTrue(a.copy(endsAt = null).isVisibleAt(end))
        assertEquals("Dimanche", a.textIn("en"))
    }

    @Test
    fun `refus - texte et dates`() {
        assertEquals("text", refusedField(mapOf("fr" to "x".repeat(501))))
        assertEquals("text", refusedField(mapOf("fr" to "a\u0000b")))
        assertEquals("endsAt", refusedField(startsAt = now.plusSeconds(60), endsAt = now.plusSeconds(60)))
        assertEquals("endsAt", refusedField(startsAt = now.minusSeconds(60), endsAt = now))
        assertEquals("startsAt", refusedField(startsAt = Instant.MIN))
        assertEquals("endsAt", refusedField(endsAt = Instant.MAX))
        assertIs<AnnouncementResult.Valid>(Announcement.publish(mapOf("fr" to "a\nb" + "x".repeat(497)), null, null, now))
    }
}
