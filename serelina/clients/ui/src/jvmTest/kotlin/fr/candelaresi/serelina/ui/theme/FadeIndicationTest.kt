package fr.candelaresi.serelina.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

/** L'effet d'appui de l'iPhone, vérifié sur les pixels : un carré noir posé sur du blanc. */
@OptIn(ExperimentalTestApi::class)
class FadeIndicationTest {
    @Test
    fun l_element_s_attenue_sous_le_doigt_puis_revient() = runComposeUiTest {
        showSquare()
        assertEquals(0f, brightness(), 0.02f)

        mainClock.autoAdvance = false
        onNodeWithTag("carré").performTouchInput { down(center) }
        mainClock.advanceTimeBy(200)
        assertEquals(1 - PRESSED_ALPHA, brightness(), 0.02f)

        onNodeWithTag("carré").performTouchInput { up() }
        mainClock.advanceTimeBy(RELEASE_MILLIS + 100L)
        assertEquals(0f, brightness(), 0.02f)
    }

    private fun ComposeUiTest.showSquare() = setContent {
        SerelinaTheme(pressFeedback = PressFeedback.Fade) {
            Box(Modifier.background(Color.White).testTag("carré")) {
                Box(Modifier.size(40.dp).clickable {}.background(Color.Black))
            }
        }
    }

    private fun ComposeUiTest.brightness(): Float =
        onNodeWithTag("carré").captureToImage().toPixelMap()[20, 20].red
}
