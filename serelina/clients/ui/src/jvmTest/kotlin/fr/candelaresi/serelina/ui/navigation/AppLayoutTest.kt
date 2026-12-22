package fr.candelaresi.serelina.ui.navigation

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppLayoutTest {
    @Test
    fun les_seuils_sont_ceux_de_la_charte() {
        val classes = listOf(320, 599, 600, 840, 841, 1440).map { WindowClass.of(it.dp) }
        assertEquals(
            listOf(WindowClass.Compact, WindowClass.Compact, WindowClass.Medium, WindowClass.Medium, WindowClass.Large, WindowClass.Large),
            classes,
        )
    }

    @Test
    fun le_panneau_ne_se_pose_a_cote_que_s_il_reste_la_largeur_d_un_telephone() {
        assertFalse(AppLayout(841.dp, tabs = true).panelBeside)
        assertFalse(AppLayout(1023.dp, tabs = true).panelBeside)
        assertTrue(AppLayout(1024.dp, tabs = true).panelBeside)
        // Un aidant n'a pas de barre latérale : la place y est plus tôt.
        assertTrue(AppLayout(841.dp, tabs = false).panelBeside)
    }

    @Test
    fun la_liste_et_le_detail_se_separent_quand_la_place_manque() {
        assertFalse(AppLayout(390.dp, tabs = true).twoPanes(0.dp))
        assertTrue(AppLayout(600.dp, tabs = true).twoPanes(0.dp))
        assertTrue(AppLayout(1024.dp, tabs = true).twoPanes(0.dp))
        assertFalse(AppLayout(1024.dp, tabs = true).twoPanes(PanelWidth))
        assertTrue(AppLayout(1440.dp, tabs = true).twoPanes(PanelWidth))
    }
}
