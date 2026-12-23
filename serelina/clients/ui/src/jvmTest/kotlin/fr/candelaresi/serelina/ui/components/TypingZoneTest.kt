package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Fermer le clavier d'un champ de nombre, dans une feuille : sur iPhone, ce clavier n'a pas de touche pour ça. */
@OptIn(ExperimentalTestApi::class)
class TypingZoneTest {
    private var open by mutableStateOf(true)
    private var typed = "120"
    private var given = 0

    private fun ComposeUiTest.typeInSheet() {
        setContent {
            SerelinaTheme {
                if (open) {
                    Sheet("Biberon", { open = false }) {
                        Stepper(typed, "ml", "10", "Volume", {}, {}, typing = Typing({ true }, {}, { typed = it; true }))
                        Text("Contenu", Modifier.height(300.dp))
                        SecondaryButton("Maternel", { given++ })
                    }
                }
            }
        }
        type()
    }

    private fun ComposeUiTest.type() {
        onNode(hasSetTextAction()).performClick()
        onNode(hasSetTextAction()).performTextReplacement("90")
        onNode(hasSetTextAction()).assertIsFocused()
    }

    private fun ComposeUiTest.pull(from: String) {
        onNodeWithText(from).performTouchInput { swipeDown(centerY, centerY + 300f, durationMillis = 100) }
        waitForIdle()
    }

    @Test
    fun toucher_ailleurs_ferme_le_clavier_et_garde_le_nombre() = runComposeUiTest {
        typeInSheet()
        onNodeWithText("Contenu").performClick()
        onNode(hasSetTextAction()).assertIsNotFocused()
        assertEquals("90", typed)
        assertTrue(open)
    }

    @Test
    fun toucher_un_bouton_ferme_le_clavier_et_fait_son_action() = runComposeUiTest {
        typeInSheet()
        onNodeWithText("Maternel").performClick()
        onNode(hasSetTextAction()).assertIsNotFocused()
        assertEquals(1, given)
    }

    @Test
    fun toucher_le_champ_ou_l_on_tape_garde_le_clavier() = runComposeUiTest {
        typeInSheet()
        onNode(hasSetTextAction()).performClick()
        onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun tirer_la_feuille_ferme_d_abord_le_clavier_puis_la_feuille() = runComposeUiTest {
        typeInSheet()
        listOf("Biberon", "Contenu").forEach { from ->
            if (!open) {
                open = true
                waitForIdle()
                type()
            }
            pull(from)
            onNode(hasSetTextAction()).assertIsNotFocused()
            assertTrue(open, "la feuille reste, tirée par $from")
            assertEquals("90", typed)
            pull(from)
            assertFalse(open, "la feuille part, tirée par $from")
        }
    }

    @Test
    fun toucher_le_fond_ferme_d_abord_le_clavier_puis_la_feuille() = runComposeUiTest {
        typeInSheet()
        val touchOutside = { onAllNodes(isRoot()).onLast().performTouchInput { click(Offset(20f, 20f)) } }
        touchOutside().assertExists()
        waitForIdle()
        onNode(hasSetTextAction()).assertIsNotFocused()
        assertTrue(open)
        assertEquals("90", typed)
        touchOutside().assertExists()
        waitForIdle()
        assertFalse(open)
    }

    @Test
    fun la_croix_ferme_la_feuille_meme_pendant_la_frappe() = runComposeUiTest {
        typeInSheet()
        onNode(hasClickAction() and (hasContentDescription("Fermer") or hasContentDescription("Close"))).performClick()
        waitForIdle()
        assertFalse(open)
    }

    @Test
    fun le_contenu_qui_revient_seul_vers_le_champ_garde_le_clavier() = runComposeUiTest {
        setContent {
            SerelinaTheme {
                Sheet("Biberon", {}) {
                    Stepper(typed, "ml", "10", "Volume", {}, {}, typing = Typing({ true }, {}, { typed = it; true }))
                    Text("Contenu", Modifier.height(2000.dp))
                }
            }
        }
        type()
        onNodeWithText("Contenu").performTouchInput { swipeUp(centerY, centerY - 500f) }
        waitForIdle()
        onNode(hasSetTextAction()).performTextInput("5")
        waitForIdle()
        onNode(hasSetTextAction()).assertIsDisplayed()
        onNode(hasSetTextAction()).assertIsFocused()
    }
}
