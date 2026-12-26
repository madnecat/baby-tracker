package fr.candelaresi.serelina.ui.text

import kotlin.test.Test
import kotlin.test.assertEquals

class NameTextsTest {
    @Test
    fun de_s_elide_devant_une_voyelle_ou_un_h() {
        assertEquals("de Léa", frenchOf("Léa"))
        assertEquals("d’Emma", frenchOf("Emma"))
        assertEquals("d’Élise", frenchOf("Élise"))
        assertEquals("d’Hugo", frenchOf("Hugo"))
        assertEquals("d’Yves", frenchOf("Yves"))
        assertEquals("de Yann", frenchOf("Yann"))
    }
}
