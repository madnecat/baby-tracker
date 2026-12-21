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

    private fun window(list: List<Contraction>, length: Duration = ContractionWindow.LAST_HOUR) =
        ContractionWindow.of(ContractionSeries.group(list).lastOrNull(), now, length)

    @Test
    fun `derniere heure, nombre, ecart moyen, duree moyenne`() {
        val w = window(listOf(ago(70), ago(30, 50), ago(24, 70), ago(19, 60)))
        assertEquals(3, w.count)
        assertEquals(Duration.ofSeconds(330), w.meanGap) // 6 min et 5 min
        assertEquals(Duration.ofSeconds(60), w.meanDuration)
    }

    @Test
    fun `pile 60 min avant, hors de la fenetre`() {
        val w = window(listOf(ago(60), ago(59)))
        assertEquals(1, w.count)
        assertNull(w.meanGap)
    }

    @Test
    fun `contraction en cours comptee, sans duree`() {
        val w = window(listOf(ago(5), ago(0, seconds = null)))
        assertEquals(2, w.count)
        assertEquals(Duration.ofMinutes(5), w.meanGap)
        assertEquals(Duration.ofSeconds(60), w.meanDuration)
    }

    @Test
    fun `deux heures, seulement la serie la plus recente`() {
        // 110 min et 100 min : une série finie ; 70 min de calme ; puis 30 min et 25 min.
        val list = listOf(ago(110), ago(100), ago(30), ago(25))
        val w = window(list, ContractionWindow.LAST_TWO_HOURS)
        assertEquals(2, w.count)
        assertEquals(Duration.ofMinutes(5), w.meanGap) // pas l'heure de calme entre les deux séries
    }

    @Test
    fun `une contraction notee un peu en avance compte`() {
        val ahead = Contraction(EventId.random(), now.plusSeconds(120), null, null)
        assertEquals(2, window(listOf(ago(3), ahead)).count)
    }

    @Test
    fun `aucune contraction`() {
        val w = ContractionWindow.of(null, now, ContractionWindow.LAST_HOUR)
        assertEquals(0, w.count)
        assertNull(w.meanDuration)
    }
}
