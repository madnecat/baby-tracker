package fr.candelaresi.serelina.ui.main

import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MainOpeningTest {
    private fun theme(longAbsence: Boolean = true, writing: Boolean = false, night: Boolean = false) =
        coverTheme(longAbsence, writing, night, ThemeMode.Dark)

    @Test
    fun la_fleur_prend_le_theme_de_l_ecran() {
        assertEquals(ThemeMode.Dark, theme())
        assertEquals(ThemeMode.Night, theme(night = true))
    }

    @Test
    fun pas_de_fleur_apres_un_aller_retour_ni_sur_une_saisie() {
        assertNull(theme(longAbsence = false))
        assertNull(theme(writing = true, night = true))
    }
}
