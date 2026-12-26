package fr.candelaresi.serelina.ui.contraction

import fr.candelaresi.serelina.contract.ContractionSpreadResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class SpanTextsTest {
    @Test
    fun environ_arrondit_a_la_demi_minute_sous_10_min_puis_a_la_minute() {
        assertEquals(5.minutes + 30.seconds, (5.minutes + 20.seconds).about())
        assertEquals(5.minutes, (5.minutes + 10.seconds).about())
        assertEquals(12.minutes, (12.minutes + 20.seconds).about())
    }

    @Test
    fun un_ecart_ne_devient_jamais_zero() = assertEquals(1.minutes, 20.seconds.toMinute())

    @Test
    fun deux_valeurs_de_meme_unite_ne_l_ecrivent_qu_une_fois() {
        val spread = ContractionSpreadResponse(firstSeconds = 662, lastSeconds = 298, minSeconds = 298, maxSeconds = 662, meanSeconds = 480)
        assertEquals(Span(11.minutes, 5.minutes), spread.gapChange())
        assertEquals(Span(5.minutes, 11.minutes), spread.gapRange())
        assertTrue(spread.gapChange().sharesUnit)
        assertFalse(Span(40.seconds, 1.minutes).sharesUnit)
    }

    @Test
    fun les_graduations_sont_rondes_et_couvrent_le_plus_long_ecart() {
        assertEquals(listOf(5.minutes, 10.minutes, 15.minutes), GapScale(11.minutes).levels)
        assertEquals(listOf(1.minutes), GapScale(40.seconds).levels)
        assertTrue(GapScale(75.minutes).top >= 75.minutes)
    }

    @Test
    fun quatre_heures_rondes_au_plus_sous_le_graphique() {
        val start = Instant.parse("2025-12-02T01:15:00Z")
        val hours = hoursBetween(start, start + 2.hours)
        assertEquals(listOf("01:30", "02:00", "02:30", "03:00"), hours.map { "$it".substring(11, 16) })
        assertEquals(listOf(start), hoursBetween(start, start + 4.minutes))
    }
}
