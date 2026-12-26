package fr.candelaresi.serelina.ui.navigation

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NavigatorTest {
    private val navigator = Navigator(mutableStateOf(Tab.Household), mutableStateOf(null), Tab.entries.associateWith { mutableStateListOf(Screen.Root(it)) })
    private val lea = Screen.Child("lea")
    private val features = Screen.Features("lea")

    @Test
    fun un_detail_en_remplace_un_autre() {
        navigator.open(lea)
        navigator.open(Screen.Member("maman"))
        navigator.back()
        assertEquals(Screen.Root(Tab.Household), navigator.current)
    }

    @Test
    fun les_fonctions_s_ouvrent_par_dessus_le_profil_et_y_ramenent() {
        navigator.open(lea)
        navigator.open(features)
        assertEquals(features, navigator.current)
        navigator.back()
        assertEquals(lea, navigator.current)
    }

    /** Sur une grande fenêtre, la liste reste à côté des fonctions. */
    @Test
    fun une_autre_ligne_remplace_le_profil_et_ses_fonctions() {
        navigator.open(lea)
        navigator.open(features)
        navigator.open(Screen.Child("tom"))
        navigator.back()
        assertEquals(Screen.Root(Tab.Household), navigator.current)
    }

    @Test
    fun un_autre_foyer_ne_garde_rien_d_ouvert() {
        navigator.open(lea)
        navigator.openPanel(Panel.ChildName("lea"))
        navigator.restart()
        assertNull(navigator.panel)
        assertEquals(Screen.Root(Tab.Today), navigator.current)
        navigator.show(Tab.Household)
        assertEquals(Screen.Root(Tab.Household), navigator.current)
    }
}
