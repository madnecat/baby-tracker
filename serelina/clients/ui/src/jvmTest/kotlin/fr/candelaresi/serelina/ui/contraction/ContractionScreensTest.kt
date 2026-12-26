package fr.candelaresi.serelina.ui.contraction

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

/** Les contractions, avec les données d'exemple. Les tests s'affichent en français ou en anglais selon la machine. */
@OptIn(ExperimentalTestApi::class)
class ContractionScreensTest : ModelTest() {
    private fun onPhone(test: suspend ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 390, height = 844) {
        setContent { Box(Modifier.requiredSize(390.dp, 844.dp)) { SampleMain(ThemeMode.Light, {}, onQuit = {}) } }
        test()
    }

    private fun ComposeUiTest.showMom() {
        onNode(hasContentDescription("Léa", substring = true) and hasClickAction()).performClick()
        waitForIdle()
        onAllNodes(hasText("Maman") and (hasClickAction() or isSelectable())).onLast().performClick()
        waitForIdle()
    }

    private fun either(french: String, english: String) = hasText(french) or hasText(english)
    private fun ComposeUiTest.start() = onNode(either("un appui au début", "press when it starts") and hasClickAction())
    private fun ComposeUiTest.end() = onNode(either("un appui à la fin", "press when it ends") and hasClickAction())

    /** Le second appui d'un double appui ne compte pas : on attend, comme un doigt. */
    private fun ComposeUiTest.press(button: SemanticsNodeInteraction) {
        button.performClick()
        waitForIdle()
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
    }

    @Test
    fun un_double_appui_ne_termine_pas_la_contraction() = onPhone {
        showMom()
        start().performClick()
        waitForIdle()
        end().performClick()
        waitForIdle()
        end().assertIsDisplayed()
    }

    @Test
    fun le_grand_bouton_ne_bouge_pas_entre_le_debut_et_la_fin() = onPhone {
        showMom()
        val before = start().getBoundsInRoot()
        press(start())
        assertEquals(before, end().getBoundsInRoot())
        press(end())
        assertEquals(before, start().getBoundsInRoot())
    }

    @Test
    fun l_intensite_se_dit_en_un_appui_sans_rien_ouvrir() = onPhone {
        showMom()
        press(start())
        // Pendant, elle ne se demande pas.
        onNode(either("Légère", "Mild")).assertDoesNotExist()
        press(end())
        onNode(either("Légère", "Mild")).performClick()
        waitForIdle()
        onNode(either("Légère", "Mild")).assertIsSelected()
        start().assertIsDisplayed()
    }

    @Test
    fun un_appui_par_erreur_s_annule() = onPhone {
        showMom()
        press(start())
        onNode(either("Annuler (appui par erreur)", "Cancel (pressed by mistake)")).performClick()
        waitForIdle()
        start().assertIsDisplayed()
    }

    private fun ComposeUiTest.logContraction() {
        onNode(hasContentDescription("Noter") or hasContentDescription("Log")).performClick()
        waitForIdle()
        onAllNodes(hasText("Maman") and (hasClickAction() or isSelectable())).onLast().performClick()
        waitForIdle()
        press(onAllNodes(hasText("Contraction") and hasClickAction()).onLast())
    }

    @Test
    fun la_tuile_de_noter_demarre_la_contraction_depuis_une_autre_personne() = onPhone {
        logContraction()
        end().assertIsDisplayed()
    }

    @Test
    fun la_tuile_de_noter_demarre_la_contraction_sur_son_propre_ecran() = onPhone {
        showMom()
        logContraction()
        end().assertIsDisplayed()
        // Elle tourne déjà : la tuile y mène, sans l'arrêter ni en démarrer une autre.
        logContraction()
        end().assertIsDisplayed()
    }

    @Test
    fun une_serie_passee_n_a_pas_les_onglets_de_maintenant() = onPhone {
        showMom()
        onNode(isSelectable() and hasText("Journal")).performClick()
        waitForIdle()
        onNode(hasClickAction() and (hasText("Hier", substring = true) or hasText("Yesterday", substring = true))).performClick()
        waitForIdle()
        onNode(isSelectable() and hasText("2", substring = true)).assertDoesNotExist()
        onNode(hasText("7", substring = true) and hasText("contractions", substring = true)).assertIsDisplayed()
    }
}
