package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class WheelTest {
    private val values = (370..400).map { "${it / 10},${it % 10}" }
    private var selected by mutableIntStateOf(10)

    private fun ComposeUiTest.showWheel() = setContent {
        SerelinaTheme { Wheel(values, selected, { selected = it }, "Température", Modifier.width(200.dp), unit = "°C") }
    }

    private fun ComposeUiTest.wheel() = onNodeWithContentDescription("Température")

    private fun reads(value: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    @Test
    fun faire_glisser_la_roue_change_la_valeur() = runComposeUiTest {
        showWheel()
        wheel().assert(reads("38,0 °C")).performTouchInput { swipeUp(durationMillis = 400) }
        waitForIdle()
        assertTrue(selected > 10, "valeur choisie : ${values[selected]}")
        wheel().assert(reads("${values[selected]} °C"))
    }

    @Test
    fun le_lecteur_d_ecran_avance_d_une_valeur() = runComposeUiTest {
        showWheel()
        wheel().performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(11f)) }
        waitForIdle()
        assertEquals(11, selected)
        wheel().assert(reads("38,1 °C"))
    }

    @Test
    fun toucher_une_voisine_l_amene_au_milieu() = runComposeUiTest {
        showWheel()
        wheel().performTouchInput { click(center.copy(y = center.y + 40.dp.toPx())) }
        waitForIdle()
        assertEquals(11, selected)
    }

    @Test
    fun la_roue_suit_une_valeur_changee_ailleurs() = runComposeUiTest {
        showWheel()
        selected = 25
        waitForIdle()
        assertEquals(25, selected)
        wheel().performTouchInput { click(center.copy(y = center.y - 40.dp.toPx())) }
        waitForIdle()
        assertEquals(24, selected)
    }

    @Test
    fun une_valeur_changee_pendant_le_defilement_l_emporte() = runComposeUiTest {
        showWheel()
        mainClock.autoAdvance = false
        wheel().performTouchInput { swipeUp(durationMillis = 100) }
        mainClock.advanceTimeBy(50)
        selected = 0
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(0, selected)
        // La roue montre bien la première valeur : sa voisine du dessous est la deuxième.
        wheel().performTouchInput { click(center.copy(y = center.y + 40.dp.toPx())) }
        waitForIdle()
        assertEquals(1, selected)
    }

    @Test
    fun la_roue_revient_quand_l_ecran_refuse_la_valeur() = runComposeUiTest {
        setContent {
            SerelinaTheme { Wheel(values, 10, { selected = it }, "Température", Modifier.width(200.dp)) }
        }
        wheel().performTouchInput { swipeUp(durationMillis = 400) }
        waitForIdle()
        assertTrue(selected > 11, "valeur demandée : ${values[selected]}")
        wheel().performTouchInput { click(center.copy(y = center.y + 40.dp.toPx())) }
        waitForIdle()
        assertEquals(11, selected)
    }
}
