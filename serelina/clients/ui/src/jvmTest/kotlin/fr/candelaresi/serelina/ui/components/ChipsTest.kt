package fr.candelaresi.serelina.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ChipsTest {
    @Test
    fun la_pastille_touchee_devient_la_seule_choisie() = runComposeUiTest {
        var selected by mutableStateOf<Int?>(null)
        setContent { SerelinaTheme { SingleChoiceChips(listOf("Gauche", "Droite"), selected, { selected = it }) } }
        onNodeWithText("Droite")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
            .performClick()
            .assertIsSelected()
        onNodeWithText("Gauche").assertIsNotSelected()
    }

    @Test
    fun toucher_la_pastille_choisie_rappelle_son_index() = runComposeUiTest {
        val calls = mutableListOf<Int>()
        setContent { SerelinaTheme { SingleChoiceChips(listOf("Gauche", "Droite"), 1, { calls += it }) } }
        onNodeWithText("Droite").performClick()
        assertEquals(listOf(1), calls)
    }

    @Test
    fun une_pastille_desactivee_ne_fait_rien() = runComposeUiTest {
        var taps = 0
        setContent { SerelinaTheme { ChoiceChip("Autre", false, { taps++ }, enabled = false) } }
        onNodeWithText("Autre").assertIsNotEnabled().performClick()
        assertEquals(0, taps)
    }
}
