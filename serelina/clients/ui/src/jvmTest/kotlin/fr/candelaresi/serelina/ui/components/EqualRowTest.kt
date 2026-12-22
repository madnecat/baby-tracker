package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class EqualRowTest {
    private fun ComposeUiTest.showButtons(textScale: Float) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, textScale)) {
            SerelinaTheme {
                EqualRow(Modifier.width(320.dp)) {
                    listOf("Pause", "Changer", "Arrêter").forEach { SecondaryButton(it, {}, size = ButtonSize.Card) }
                }
            }
        }
    }

    private fun ComposeUiTest.top(text: String) = onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun les_boutons_sont_cote_a_cote_quand_ils_tiennent() = runComposeUiTest {
        showButtons(textScale = 1f)
        assertEquals(top("Pause"), top("Arrêter"))
    }

    @Test
    fun les_boutons_s_empilent_quand_le_texte_est_agrandi() = runComposeUiTest {
        showButtons(textScale = 2f)
        assertTrue(top("Pause") < top("Changer") && top("Changer") < top("Arrêter"))
    }

    @Test
    fun une_largeur_sans_limite_ne_plante_pas() = runComposeUiTest {
        setContent {
            SerelinaTheme {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    EqualRow { listOf("Oui", "Peut-être").forEach { SecondaryButton(it, {}) } }
                }
            }
        }
        assertEquals(top("Oui"), top("Peut-être"))
    }
}
