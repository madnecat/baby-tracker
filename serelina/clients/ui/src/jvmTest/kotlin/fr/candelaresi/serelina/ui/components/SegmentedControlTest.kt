package fr.candelaresi.serelina.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SegmentedControlTest {
    @Test
    fun le_segment_touche_devient_l_onglet_choisi() = runComposeUiTest {
        var selected by mutableStateOf(0)
        setContent { SerelinaTheme { SegmentedControl(listOf("Jour", "Semaine"), selected, { selected = it }) } }
        onNodeWithText("Jour").assertIsSelected()
        onNodeWithText("Semaine")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .assertIsNotSelected()
            .performClick()
            .assertIsSelected()
        onNodeWithText("Jour").assertIsNotSelected()
    }
}
