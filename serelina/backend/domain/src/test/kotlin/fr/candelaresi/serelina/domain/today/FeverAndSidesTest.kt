package fr.candelaresi.serelina.domain.today

import fr.candelaresi.serelina.domain.EventId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.domain.event.BreastfeedingDetails
import fr.candelaresi.serelina.domain.event.Event
import fr.candelaresi.serelina.domain.event.EventDetails
import fr.candelaresi.serelina.domain.event.EventType
import fr.candelaresi.serelina.domain.event.NoDetails
import fr.candelaresi.serelina.domain.event.Side
import fr.candelaresi.serelina.domain.event.SideTimes
import fr.candelaresi.serelina.domain.event.TemperatureDetails
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FeverAndSidesTest {
    private val now = Instant.parse("2026-03-29T12:00:00Z")
    private val lea = PersonId(UUID.randomUUID())

    private fun event(type: EventType, start: String, end: String? = null, details: EventDetails = NoDetails) =
        Event(EventId(UUID.randomUUID()), lea, type, Instant.parse(start), end?.let(Instant::parse), null, details, null)

    private fun feed(first: Side?, left: Int, right: Int, end: String = "2026-03-29T11:00:00Z") = event(
        EventType.BREASTFEEDING, "2026-03-29T10:30:00Z", end,
        BreastfeedingDetails(first, SideTimes(left, right), emptyList(), null, null, null, null),
    )

    @Test
    fun `fievre - toute mesure de moins de 6 h, sans seuil, prise des 24 dernieres heures`() {
        val normal = event(EventType.TEMPERATURE, "2026-03-29T06:00:00Z", details = TemperatureDetails(368))
        val dose = event(EventType.MEDICATION, "2026-03-28T12:00:00Z")
        val fever = assertNotNull(Fever.of(normal, dose, now), "6 h pile : encore là, même à 36,8 °C")
        assertEquals(dose, fever.lastDose)
        assertNull(Fever.of(normal, dose, now.plusSeconds(1)))
        val oldDose = dose.copy(startedAt = Instant.parse("2026-03-28T11:59:59Z"))
        assertNull(assertNotNull(Fever.of(normal, oldDose, now)).lastDose, "Prise de plus de 24 h : la carte reste, sans la prise")
    }

    @Test
    fun `cote suggere - un cote donne l'autre, les deux l'autre que le premier, rien apres 12 h`() {
        assertEquals(Side.RIGHT, FeedSides.suggestedNext(feed(Side.LEFT, 600, 0), now))
        assertEquals(Side.LEFT, FeedSides.suggestedNext(feed(Side.LEFT, 0, 600), now), "Un seul côté donné : celui-là compte, pas le premier annoncé")
        assertEquals(Side.RIGHT, FeedSides.suggestedNext(feed(Side.LEFT, 600, 600), now))
        assertEquals(Side.RIGHT, FeedSides.lastSide(feed(Side.LEFT, 600, 600)))
        assertEquals(Side.RIGHT, FeedSides.suggestedNext(feed(Side.LEFT, 600, 600, end = "2026-03-29T00:00:00Z"), now), "12 h pile")
        assertNull(FeedSides.suggestedNext(feed(Side.LEFT, 600, 600, end = "2026-03-28T23:59:59Z"), now))
        assertNull(FeedSides.suggestedNext(null, now))
    }
}
