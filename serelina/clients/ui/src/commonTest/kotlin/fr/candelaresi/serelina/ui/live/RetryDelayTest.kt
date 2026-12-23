package fr.candelaresi.serelina.ui.live

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class RetryDelayTest {
    @Test
    fun l_attente_double_jusqu_a_trente_secondes() {
        // Un hasard toujours au plus haut.
        val highest = object : Random() {
            override fun nextBits(bitCount: Int) = (1 shl bitCount) - 1
        }
        val delays = listOf(0, 1, 2, 3, 4, 5, 50).map { retryDelay(it, highest).inWholeMilliseconds.plus(1) / 1000 }
        assertEquals(listOf<Long>(1, 2, 4, 8, 16, 30, 30), delays)
        assertTrue(retryDelay(0) >= 0.5.seconds)
    }
}
