package fr.candelaresi.serelina.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class SystemBarsTest {
    @Test
    fun les_icones_du_systeme_s_opposent_au_theme() {
        assertEquals(SystemBars(lightTopIcons = true, lightBottomIcons = true), SystemBars.of(darkTheme = true))
        assertEquals(SystemBars(lightTopIcons = false, lightBottomIcons = false), SystemBars.of(darkTheme = false))
    }
}
