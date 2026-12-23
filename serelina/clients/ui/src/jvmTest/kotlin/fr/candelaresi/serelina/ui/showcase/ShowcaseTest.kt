package fr.candelaresi.serelina.ui.showcase

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test

/** La page contient tous les composants : l'afficher dans les trois thèmes les fait tous passer. */
@OptIn(ExperimentalTestApi::class)
class ShowcaseTest {
    @Test
    fun la_page_s_affiche_dans_les_trois_themes() = runComposeUiTest {
        var mode by mutableStateOf(ThemeMode.Light)
        mainClock.autoAdvance = false // Le minuteur de la page tourne sans fin.
        setContent { ShowcaseScreen(mode, { mode = it }, onClose = {}, onOpenNavigation = {}, onOpenConnection = {}) }
        listOf("Clair", "Sombre", "Nuit").forEach { theme ->
            onNodeWithText(theme).performClick()
            mainClock.advanceTimeBy(500)
            onNodeWithText(theme).assertIsSelected()
        }
        onNodeWithText("Icônes").assertExists()
    }
}
