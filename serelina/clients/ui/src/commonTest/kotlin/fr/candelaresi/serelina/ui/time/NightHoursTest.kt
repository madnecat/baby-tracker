package fr.candelaresi.serelina.ui.time

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NightHoursTest {
    @Test
    fun la_nuit_supposee_va_de_21_h_a_6_h() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 21, 22, 23), (0..23).filter(::isUsuallyNight))
    }

    @Test
    fun au_bord_de_la_nuit_l_ecran_d_avant_decide() {
        assertTrue(mayBeNight(20, wasNight = true))
        assertTrue(mayBeNight(7, wasNight = true))
        assertFalse(mayBeNight(20, wasNight = false))
        assertFalse(mayBeNight(12, wasNight = true))
        assertTrue(mayBeNight(3, wasNight = false))
    }
}
