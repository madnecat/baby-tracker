package fr.candelaresi.serelina.domain.contraction

import fr.candelaresi.serelina.domain.EventId
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

// « Dernière heure » (H8.1) et les onglets 1 h / 2 h (H8.4), B-111.
class ContractionWindowTest {
    private val now = Instant.parse("2026-12-02T03:22:00Z")

    /** Une contraction commencée [minutesAgo] minutes avant maintenant, de [seconds] secondes (`null` : en cours). */
    private fun ago(minutesAgo: Long, seconds: Long? = 60): Contraction {
        val start = now.minus(Duration.ofMinutes(minutesAgo))
        return Contraction(EventId.random(), start, seconds?.let { start.plusSeconds(it) }, null)
    }

    @Test
    fun `derniere heure, nombre, ecart moyen, duree moyenne`() {
        val list = listOf(ago(70), ago(30, 50), ago(24, 70), ago(19, 60))
        val window = ContractionWindow.of(list, now, ContractionWindow.LAST_HOUR)
        assertEquals(3, window.count)
        assertEquals(Duration.ofSeconds(330), window.meanGap) // 6 min et 5 min
        assertEquals(Duration.ofSeconds(60), window.meanDuration)
    }

    @Test
    fun `pile 60 min avant, hors de la fenetre`() {
        val window = ContractionWindow.of(listOf(ago(60), ago(59)), now, ContractionWindow.LAST_HOUR)
        assertEquals(1, window.count)
        assertNull(window.meanGap)
    }

    @Test
    fun `contraction en cours comptee, sans duree`() {
        val window = ContractionWindow.of(listOf(ago(5), ago(0, seconds = null)), now, ContractionWindow.LAST_HOUR)
        assertEquals(2, window.count)
        assertEquals(Duration.ofMinutes(5), window.meanGap)
        assertEquals(Duration.ofSeconds(60), window.meanDuration)
    }

    @Test
    fun `deux heures, ou rien`() {
        val list = listOf(ago(110), ago(30))
        assertEquals(2, ContractionWindow.of(list, now, ContractionWindow.LAST_TWO_HOURS).count)
        val empty = ContractionWindow.of(emptyList(), now, ContractionWindow.LAST_HOUR)
        assertEquals(0, empty.count)
        assertNull(empty.meanDuration)
    }
}
