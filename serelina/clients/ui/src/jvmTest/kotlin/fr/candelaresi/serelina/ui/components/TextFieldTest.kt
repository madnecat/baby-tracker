package fr.candelaresi.serelina.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TextFieldTest {
    @Test
    fun on_saisit_dans_le_champ_nomme_par_son_libelle() = runComposeUiTest {
        var value by mutableStateOf("")
        setContent { SerelinaTheme { TextField(value, { value = it }, "Prénom") } }
        onNodeWithContentDescription("Prénom").performTextInput("Lou")
        assertEquals("Lou", value)
        // Le libellé visible ne fait pas un second arrêt du lecteur d'écran.
        onNodeWithText("Prénom").assertDoesNotExist()
    }

    @Test
    fun une_erreur_est_annoncee() = runComposeUiTest {
        setContent {
            SerelinaTheme { TextField("abc", {}, "Mot de passe", error = "Trop court", password = true) }
        }
        onNodeWithContentDescription("Mot de passe")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Trop court"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        onNodeWithText("Trop court")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
