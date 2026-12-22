package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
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
class EntryTileTest {
    @Test
    fun une_tuile_est_un_seul_bouton_avec_sa_valeur_probable() = runComposeUiTest {
        var taps = 0
        setContent { SerelinaTheme { EntryTile(Res.drawable.ic_biberon, "Biberon", { taps++ }, detail = "120 ml") } }
        onNodeWithText("Biberon")
            .assertTextContains("120 ml")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        assertEquals(1, taps)
    }

    @Test
    fun un_grand_choix_reste_selectionne() = runComposeUiTest {
        var kind by mutableStateOf<String?>(null)
        setContent {
            SerelinaTheme { Row { listOf("Pipi", "Selles").forEach { ChoiceTile(it, it == kind, { kind = it }) } } }
        }
        onNodeWithText("Pipi").assertIsNotSelected()
        onNodeWithText("Selles").performClick().assertIsSelected()
        onNodeWithText("Pipi").assertIsNotSelected()
    }
}
