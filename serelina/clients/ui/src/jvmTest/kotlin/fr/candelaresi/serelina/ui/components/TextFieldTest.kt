package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.text.input.ImeAction
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class TextFieldTest {
    @Test
    fun on_saisit_dans_le_champ_nomme_par_son_libelle() = runComposeUiTest {
        val state = TextFieldState()
        setContent { SerelinaTheme { TextField(state, "Prénom") } }
        onNodeWithContentDescription("Prénom").performTextInput("Lou")
        assertEquals("Lou", state.text.toString())
        // Le libellé visible ne fait pas un second arrêt du lecteur d'écran.
        onNodeWithText("Prénom").assertDoesNotExist()
    }

    @Test
    fun une_erreur_est_annoncee() = runComposeUiTest {
        setContent {
            SerelinaTheme { TextField(TextFieldState("abc"), "Mot de passe", error = "Trop court", password = true) }
        }
        onNodeWithContentDescription("Mot de passe")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Trop court"))
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        onNodeWithText("Trop court")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }

    @Test
    fun afficher_le_mot_de_passe_garde_le_focus() = runComposeUiTest {
        var revealed by mutableStateOf(false)
        setContent {
            SerelinaTheme { TextField(TextFieldState("abc"), "Mot de passe", password = true, revealed = revealed) }
        }
        onNodeWithContentDescription("Mot de passe").performClick().assertIsFocused()
        revealed = true
        waitForIdle()
        onNodeWithContentDescription("Mot de passe").assertIsFocused()
    }

    @Test
    fun valider_au_clavier_ferme_toujours_le_clavier() = runComposeUiTest {
        var sent = 0
        setContent {
            SerelinaTheme {
                Column {
                    TextField(TextFieldState(), "E-mail", keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                    TextField(
                        TextFieldState("abc"),
                        "Mot de passe",
                        password = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        onKeyboardAction = { sent++ },
                    )
                }
            }
        }
        onNodeWithContentDescription("E-mail").performClick().performImeAction()
        // Sans focus, le téléphone n'a plus de clavier à montrer.
        onNodeWithContentDescription("Mot de passe").assertIsFocused().performImeAction()
        onNodeWithContentDescription("Mot de passe").assertIsNotFocused()
        assertEquals(1, sent)
    }
}
