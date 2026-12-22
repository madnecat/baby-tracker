package fr.candelaresi.serelina.ui

import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

class SystemBarsTest {
    @Test
    fun les_icones_du_systeme_s_opposent_au_theme() {
        val lightIcons = ThemeMode.entries.associateWith { SystemBars.of(it.colors.isDark).lightTopIcons }
        assertEquals(mapOf(ThemeMode.Light to false, ThemeMode.Dark to true, ThemeMode.Night to true), lightIcons)
    }
}
