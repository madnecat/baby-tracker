package fr.candelaresi.serelina.ui.components

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class CardTest {
    @Test
    fun la_carte_type_se_lit_d_un_bloc() = runComposeUiTest {
        setContent {
            SerelinaTheme {
                SummaryCard("Prochain sommeil", "vers 14 h 20", note = "estimation", detail = "éveillée depuis 1 h 35")
            }
        }
        onNodeWithText("Prochain sommeil")
            .assertTextContains("estimation")
            .assertTextContains("vers 14 h 20")
            .assertTextContains("éveillée depuis 1 h 35")
    }

    @Test
    fun toute_la_carte_se_touche_quand_elle_a_une_action() = runComposeUiTest {
        var taps = 0
        setContent { SerelinaTheme { SummaryCard("Prochain sommeil", "vers 14 h 20", onClick = { taps++ }) } }
        onNodeWithText("vers 14 h 20")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        assertEquals(1, taps)
    }
}
