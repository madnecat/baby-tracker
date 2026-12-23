package fr.candelaresi.serelina.ui.main

import fr.candelaresi.serelina.ui.time.timeZones
import fr.candelaresi.serelina.ui.today.cards.medicalNumber
import fr.candelaresi.serelina.ui.units.fahrenheitTenths
import fr.candelaresi.serelina.ui.units.ounceTenths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MainRulesTest {
    @Test
    fun la_nuit_supposee_va_de_21_h_a_6_h() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 21, 22, 23), (0..23).filter(::isUsuallyNight))
    }

    @Test
    fun le_numero_d_appel_suit_le_pays_et_ne_se_devine_pas() {
        assertEquals("15", medicalNumber(timeZones.get("Europe/Paris")))
        assertEquals("111", medicalNumber(timeZones.get("Europe/London")))
        assertNull(medicalNumber(timeZones.get("America/New_York")))
    }

    @Test
    fun les_unites_imperiales_s_arrondissent_au_dixieme() {
        assertEquals(41, ounceTenths(120))
        assertEquals(1006, fahrenheitTenths(381))
        assertEquals(986, fahrenheitTenths(370))
    }
}
