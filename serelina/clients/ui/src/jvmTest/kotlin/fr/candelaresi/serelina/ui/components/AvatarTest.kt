package fr.candelaresi.serelina.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AvatarTest {
    @Test
    fun l_initiale_est_la_premiere_lettre_en_majuscule() {
        assertEquals("L", initialOf("léa"))
        assertEquals("É", initialOf("élodie"))
        assertEquals("", initialOf(""))
    }

    @Test
    fun l_avatar_n_est_pas_lu_seul_le_prenom_l_est() = runComposeUiTest {
        setContent { SerelinaTheme { PersonTag(ShownPerson("Léa")) } }
        onNodeWithText("Léa").assertExists()
        onNodeWithText("L").assertDoesNotExist()
    }

    @Test
    fun choisir_une_personne_la_selectionne() = runComposeUiTest {
        var selected by mutableIntStateOf(0)
        setContent { SerelinaTheme { PersonPicker(listOf("Léa", "Maman").map { ShownPerson(it) }, selected, { selected = it }) } }
        onNodeWithText("Léa").assertIsSelected()
        onNodeWithText("Maman")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
            .assertIsNotSelected()
            .performClick()
            .assertIsSelected()
        onNodeWithText("Léa").assertIsNotSelected()
        assertEquals(1, selected)
    }
}
