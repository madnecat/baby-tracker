package fr.candelaresi.serelina.ui.units

import kotlin.test.Test
import kotlin.test.assertEquals

class GrowthUnitsTest {
    @Test
    fun un_poids_garde_ses_grammes() {
        assertEquals("5,20", kilogramsText(5200, ","))
        assertEquals("5,205", kilogramsText(5205, ","))
        assertEquals("0,05", kilogramsText(50, ","))
    }

    /** Relire une valeur anglaise ne la change pas : sinon, chaque ouverture de la feuille la ferait dériver. */
    @Test
    fun les_livres_et_les_pouces_reviennent_a_eux_memes() {
        (0..3000).forEach { assertEquals(it, ounceTenthsOfGrams(gramsOfOunceTenths(it))) }
        (50..400).forEach { assertEquals(it, inchTenths(mmOfInchTenths(it))) }
    }
}
