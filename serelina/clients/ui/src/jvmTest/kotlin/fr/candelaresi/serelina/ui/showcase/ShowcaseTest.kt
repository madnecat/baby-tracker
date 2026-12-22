package fr.candelaresi.serelina.ui.showcase

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.SystemBars
import kotlin.test.Test
import kotlin.test.assertEquals

/** La page contient tous les composants : l'afficher dans les trois thèmes les fait tous passer. */
@OptIn(ExperimentalTestApi::class)
class ShowcaseTest {
    @Test
    fun la_page_s_affiche_dans_les_trois_themes() = runComposeUiTest {
        var bars: SystemBars? = null
        mainClock.autoAdvance = false // Le minuteur de la page tourne sans fin.
        setContent { ShowcaseScreen(onClose = {}, onSystemBars = { bars = it }) }
        listOf("Clair" to false, "Sombre" to true, "Nuit" to true).forEach { (theme, lightIcons) ->
            onNodeWithText(theme).performClick()
            mainClock.advanceTimeBy(500)
            onNodeWithText(theme).assertIsSelected()
            assertEquals(SystemBars(lightIcons, lightIcons), bars)
        }
        onNodeWithText("Icônes").assertExists()
    }
}
