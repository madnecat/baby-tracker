package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode

/** Ouvre le Foyer de la page de démonstration. Les tests s'affichent en français ou en anglais selon la machine. */
@OptIn(ExperimentalTestApi::class)
abstract class HouseholdRig : ModelTest() {
    protected fun onHousehold(width: Dp = 390.dp, test: suspend ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 1440, height = 2400) {
        setContent { Box(Modifier.requiredSize(width, 2400.dp)) { SampleMain(ThemeMode.Light, {}, onQuit = {}) } }
        onNode(isSelectable() and text("Foyer", "Household")).performClick()
        waitForIdle()
        test()
    }

    protected fun text(french: String, english: String): SemanticsMatcher = hasText(french, substring = true) or hasText(english, substring = true)

    protected fun ComposeUiTest.press(french: String, english: String = french) {
        onAllNodes(hasClickAction() and text(french, english)).onLast().performClick()
        waitForIdle()
    }
}
