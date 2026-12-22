package fr.candelaresi.serelina.ui.components

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_x
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals

/** `runComposeUiTest` affiche le composant et le touche, comme bUnit pour un composant Blazor. */
@OptIn(ExperimentalTestApi::class)
class ButtonsTest {
    @Test
    fun un_bouton_se_touche_et_se_presente_comme_un_bouton() = runComposeUiTest {
        var taps = 0
        setContent { SerelinaTheme { PrimaryButton("Enregistrer", { taps++ }) } }
        onNodeWithText("Enregistrer")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        assertEquals(1, taps)
    }

    @Test
    fun un_bouton_desactive_ne_fait_rien() = runComposeUiTest {
        var taps = 0
        setContent { SerelinaTheme { SecondaryButton("Attendre", { taps++ }, enabled = false) } }
        onNodeWithText("Attendre").assertIsNotEnabled().performClick()
        assertEquals(0, taps)
    }

    @Test
    fun une_icone_seule_a_un_nom_pour_le_lecteur_d_ecran() = runComposeUiTest {
        var taps = 0
        setContent { SerelinaTheme { IconAction(Res.drawable.ic_x, "Fermer", { taps++ }) } }
        onNodeWithContentDescription("Fermer").performClick()
        assertEquals(1, taps)
    }
}
