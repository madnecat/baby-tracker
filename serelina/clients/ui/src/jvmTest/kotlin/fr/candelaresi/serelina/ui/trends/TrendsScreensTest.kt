package fr.candelaresi.serelina.ui.trends

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test

/** Les Tendances, avec les données d'exemple. Les tests s'affichent en français ou en anglais selon la machine. */
@OptIn(ExperimentalTestApi::class)
class TrendsScreensTest : ModelTest() {
    private fun onTrends(width: Dp, test: suspend ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 1440, height = 2400) {
        setContent { Box(Modifier.requiredSize(width, 2400.dp)) { SampleMain(ThemeMode.Light, {}, onQuit = {}) } }
        onNode(isSelectable() and (hasText("Tendances") or hasText("Trends"))).performClick()
        waitForIdle()
        test()
    }

    private fun ComposeUiTest.press(french: String, english: String) = onAllNodes(hasClickAction() and (hasText(french) or hasText(english))).onFirst().performClick()

    /** Par son titre : au milieu de la carte, c'est le graphique qui se touche. */
    private fun ComposeUiTest.openChart(french: String, english: String) =
        onAllNodes(hasClickAction() and (hasText(french) or hasText(english))).onFirst().performTouchInput { click(Offset(40f, 40f)) }

    private fun ComposeUiTest.action(french: String, english: String) = onNode(hasClickAction() and (hasContentDescription(french) or hasContentDescription(english)))

    @Test
    fun toucher_une_barre_dit_son_jour() = onTrends(390.dp) {
        openChart("Couches par jour", "Nappies per day")
        // Aujourd'hui, à moitié passé : le bout droit du graphique.
        onNode(hasContentDescription("Couches par jour") or hasContentDescription("Nappies per day")).performTouchInput { click(Offset(width - 4f, height / 2f)) }
        onNode(hasText("Mardi 2 déc.", substring = true) or hasText("Tue", substring = true), useUnmergedTree = true).assertIsDisplayed()
    }

    /** Dans la 0.20, une bulle ouverte ne se fermait plus. */
    @Test
    fun la_bulle_se_ferme_en_touchant_ailleurs_ou_la_meme_barre() = onTrends(390.dp) {
        openChart("Couches par jour", "Nappies per day")
        val bubble = onNode(hasText("Mardi 2 déc.", substring = true) or hasText("Tue", substring = true), useUnmergedTree = true)
        fun touchToday() = onNode(hasContentDescription("Couches par jour") or hasContentDescription("Nappies per day")).performTouchInput { click(Offset(width - 4f, height / 2f)) }
        touchToday()
        bubble.assertIsDisplayed()
        touchToday()
        bubble.assertDoesNotExist()
        touchToday()
        onRoot().performTouchInput { click(Offset(width / 8f, height * 0.7f)) }
        bubble.assertDoesNotExist()
    }

    @Test
    fun retirer_un_graphique_le_rend_disponible_et_le_dernier_reste() = onTrends(390.dp) {
        press("Personnaliser", "Customize")
        listOf("Sommeil par jour" to "Sleep per day", "Repas par jour" to "Feeds per day", "Couches par jour" to "Nappies per day", "Côtés de tétée" to "Breastfeeding sides")
            .forEach { (french, english) -> action("Retirer $french", "Remove $english").performClick() }
        action("Afficher Repas par jour", "Show Feeds per day").assertIsDisplayed()
        action("Retirer Croissance", "Remove Growth").assertIsNotEnabled()
    }

    @Test
    fun en_large_un_graphique_se_tire_d_une_colonne_a_l_autre() = onTrends(1440.dp) {
        press("Personnaliser", "Customize")
        val from = onNode(hasContentDescription("Déplacer Température") or hasContentDescription("Move Temperature")).getBoundsInRoot()
        val to = onNode(hasTextExactly("Déposer ici pour afficher") or hasTextExactly("Drop here to show")).getBoundsInRoot()
        onRoot().performMouseInput {
            moveTo(Offset((from.left + from.right).toPx() / 2, (from.top + from.bottom).toPx() / 2))
            press()
            moveTo(Offset((to.left + to.right).toPx() / 2, (to.top + to.bottom).toPx() / 2))
            release()
        }
        action("Retirer Température", "Remove Temperature").assertIsDisplayed()
    }

    @Test
    fun une_mesure_s_ajoute_depuis_la_liste() = onTrends(390.dp) {
        press("mesure", "measurement")
        waitForIdle()
        onNode(hasClickAction() and hasText("+10", substring = true)).performClick()
        press("Enregistrer", "Save")
        waitForIdle()
        onNode(hasText("5,21", substring = true) or hasText("5.21", substring = true)).assertIsDisplayed()
    }
}
