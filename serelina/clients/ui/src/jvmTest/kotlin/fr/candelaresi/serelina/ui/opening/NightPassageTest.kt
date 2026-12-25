package fr.candelaresi.serelina.ui.opening

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class NightPassageTest {
    private var person by mutableStateOf("ilona")
    private var night by mutableStateOf(false)
    private var sheetOpen by mutableStateOf(false)
    private var covered by mutableStateOf(false)
    private lateinit var passage: NightPassage

    private fun ComposeUiTest.show() {
        setContent { passage = rememberNightPassage(person, night, sheetOpen, covered) }
        waitForIdle()
        mainClock.autoAdvance = false
    }

    @Test
    fun l_ancien_ecran_s_efface_avant_que_le_nouveau_apparaisse() = runComposeUiTest {
        show()
        night = true
        mainClock.advanceTimeBy(200)
        assertFalse(passage.night)
        assertTrue(passage.contentAlpha in 0.01f..0.99f)
        mainClock.advanceTimeBy(250)
        assertTrue(passage.night)
        assertEquals(0f, passage.contentAlpha)
        mainClock.advanceTimeBy(1000)
        assertEquals(1f, passage.contentAlpha)
    }

    @Test
    fun rien_ne_change_tant_qu_une_feuille_est_ouverte() = runComposeUiTest {
        show()
        sheetOpen = true
        night = true
        mainClock.advanceTimeBy(3000)
        assertFalse(passage.night)
        assertEquals(1f, passage.contentAlpha)
        sheetOpen = false
        mainClock.advanceTimeBy(1500)
        assertTrue(passage.night)
        assertEquals(1f, passage.contentAlpha)
    }

    @Test
    fun un_passage_commence_finit_meme_si_une_feuille_s_ouvre() = runComposeUiTest {
        show()
        night = true
        mainClock.advanceTimeBy(200)
        sheetOpen = true
        mainClock.advanceTimeBy(1500)
        assertTrue(passage.night)
        assertEquals(1f, passage.contentAlpha)
    }

    @Test
    fun changer_de_personne_n_est_pas_un_passage() = runComposeUiTest {
        show()
        person = "camille"
        night = true
        mainClock.advanceTimeBy(50)
        assertTrue(passage.night)
        assertEquals(1f, passage.contentAlpha)
    }

    @Test
    fun sous_la_fleur_le_changement_est_immediat() = runComposeUiTest {
        show()
        covered = true
        night = true
        mainClock.advanceTimeBy(50)
        assertTrue(passage.night)
        assertEquals(1f, passage.contentAlpha)
    }
}
