package fr.candelaresi.serelina.ui.contraction

import fr.candelaresi.serelina.contract.ContractionSpreadResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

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
}
