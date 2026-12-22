package fr.candelaresi.serelina.ui.components

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertFalse

@OptIn(ExperimentalTestApi::class)
class SheetTest {
    private var open by mutableStateOf(true)

    private fun ComposeUiTest.showSheet() = setContent {
        SerelinaTheme { if (open) Sheet("Couche", { open = false }, person = "Léa") { Text("Consistance") } }
    }

    @Test
    fun la_croix_ferme_la_feuille() = runComposeUiTest {
        showSheet()
        onNodeWithText("Consistance").assertIsDisplayed()
        // Les tests s'affichent en français ou en anglais selon la machine.
        onNode(hasClickAction() and (hasContentDescription("Fermer") or hasContentDescription("Close"))).performClick()
        waitForIdle()
        assertFalse(open)
    }

    @Test
    fun la_tirer_vers_le_bas_la_ferme() = runComposeUiTest {
        showSheet()
        onNodeWithText("Couche").performTouchInput { swipeDown(startY = centerY, endY = centerY + 900f) }
        waitForIdle()
        assertFalse(open)
    }
}
