package fr.candelaresi.serelina.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TogglesTest {
    @Test
    fun toucher_le_libelle_coche_la_case() = runComposeUiTest {
        var checked by mutableStateOf(false)
        setContent { SerelinaTheme { Checkbox("J'accepte", checked, { checked = it }) } }
        onNodeWithText("J'accepte")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox))
            .assertIsOff()
            .performClick()
            .assertIsOn()
    }

    @Test
    fun une_ligne_d_interrupteur_est_un_seul_noeud() = runComposeUiTest {
        var checked by mutableStateOf(false)
        setContent { SerelinaTheme { SwitchRow("Rappels", checked, { checked = it }, detail = "Le soir") } }
        onAllNodes(isToggleable()).assertCountEquals(1)
        // Le titre et le détail sont lus avec l'interrupteur.
        onAllNodesWithText("Le soir").assertCountEquals(1)
        onNodeWithText("Rappels")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assert(SemanticsMatcher("porte le détail") { "Le soir" in it.config[SemanticsProperties.Text].map { t -> t.text } })
            .performClick()
            .assertIsOn()
    }

    @Test
    fun un_interrupteur_desactive_ne_change_pas() = runComposeUiTest {
        var changes = 0
        setContent { SerelinaTheme { Switch(true, { changes++ }, enabled = false) } }
        onNode(isToggleable()).assertIsNotEnabled().assertIsOn().performClick()
        assertEquals(0, changes)
    }
}
