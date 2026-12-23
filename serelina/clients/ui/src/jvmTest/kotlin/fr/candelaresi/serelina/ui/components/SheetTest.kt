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
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SheetTest {
    private var open by mutableStateOf(true)

    private fun ComposeUiTest.showSheet() = setContent {
        SerelinaTheme { if (open) Sheet("Couche", { open = false }, owner = Owner.Person(ShownPerson("Léa"))) { Text("Consistance") } }
    }

    @Test
    fun la_croix_ferme_la_feuille() = runComposeUiTest {
        showSheet()
        onNodeWithText("Consistance").assertIsDisplayed()
        // Les tests s'affichent en français ou en anglais selon la machine.
        onNode(hasClickAction() and (hasContentDescription("Fermer") or hasContentDescription("Close"))).performClick()
        waitForIdle()
        assertFalse(open)
    }

    /** Tire la feuille de [distance], puis lève le doigt en remontant d'un rien, comme un vrai doigt. */
    private fun ComposeUiTest.dragSlowly(from: String, distance: Float) {
        open = true
        waitForIdle()
        onNodeWithText(from).performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, distance / 20), delayMillis = 40) }
            repeat(5) { moveBy(Offset(0f, -1f), delayMillis = 40) }
            up()
        }
        waitForIdle()
    }

    @Test
    fun lachee_apres_la_moitie_elle_se_ferme_avant_elle_remonte() = runComposeUiTest {
        setContent {
            SerelinaTheme {
                if (open) Sheet("Couche", { open = false }) { Text("Consistance", Modifier.height(420.dp)) }
            }
        }
        // Par le titre, puis par le contenu : ce ne sont pas les mêmes gestes pour Compose.
        listOf("Couche", "Consistance").forEach { from ->
            val top = onNodeWithText("Couche").fetchSemanticsNode().positionInRoot.y
            dragSlowly(from, distance = 150f)
            assertTrue(open, "tirée de 150 par $from")
            assertEquals(top, onNodeWithText("Couche").fetchSemanticsNode().positionInRoot.y, "remontée à sa place")
            dragSlowly(from, distance = 330f)
            assertFalse(open, "tirée de 330 par $from")
            open = true
            waitForIdle()
        }
    }

    @Test
    fun un_geste_rapide_la_ferme_meme_court() = runComposeUiTest {
        showSheet()
        listOf("Couche", "Consistance").forEach { from ->
            open = true
            waitForIdle()
            onNodeWithText(from).performTouchInput {
                swipeDown(startY = centerY, endY = centerY + 60f, durationMillis = 60)
            }
            waitForIdle()
            assertFalse(open, "geste rapide par $from")
        }
    }

    @Test
    fun un_bouton_du_contenu_la_fait_descendre_et_n_agit_qu_une_fois() = runComposeUiTest {
        var saved = 0
        setContent {
            SerelinaTheme {
                if (open) {
                    Sheet("Couche", { open = false }) { close ->
                        PrimaryButton("Enregistrer", {
                            saved++
                            close()
                        })
                    }
                }
            }
        }
        waitForIdle()
        mainClock.autoAdvance = false
        onNodeWithText("Enregistrer").performClick()
        mainClock.advanceTimeBy(50)
        onNodeWithText("Enregistrer").performClick()
        mainClock.advanceTimeBy(100)
        // Encore à l'écran : elle descend, elle ne disparaît pas d'un coup.
        assertTrue(open)
        mainClock.autoAdvance = true
        waitForIdle()
        assertFalse(open)
        assertEquals(1, saved)
    }
}
