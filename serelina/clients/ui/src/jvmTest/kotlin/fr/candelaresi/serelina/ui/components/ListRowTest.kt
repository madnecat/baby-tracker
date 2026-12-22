package fr.candelaresi.serelina.ui.components

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_biberon
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ListRowTest {
    @Test
    fun une_ligne_est_un_seul_bouton_avec_tout_son_texte() = runComposeUiTest {
        var taps = 0
        setContent {
            SerelinaTheme {
                ListRow("Biberon", detail = "il y a 2 h", value = "120 ml", icon = Res.drawable.ic_biberon) { taps++ }
            }
        }
        onNodeWithText("Biberon")
            .assertTextContains("il y a 2 h")
            .assertTextContains("120 ml")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        assertEquals(1, taps)
    }

    @Test
    fun une_ligne_sans_action_ne_se_touche_pas_mais_se_lit_d_un_bloc() = runComposeUiTest {
        setContent { SerelinaTheme { ListRow("Langue", value = "Français") } }
        onNodeWithText("Langue").assertTextContains("Français").assertHasNoClickAction()
    }
}
