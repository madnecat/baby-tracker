package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.resources.Res
import fr.candelaresi.serelina.ui.resources.ic_biberon
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    private fun ComposeUiTest.showGrid(width: Int) = setContent {
        SerelinaTheme {
            EntryTileGrid(2, Modifier.width(width.dp)) { index, modifier ->
                EntryTile(Res.drawable.ic_biberon, listOf("Médicament", "Température")[index], {}, modifier)
            }
        }
    }

    private fun ComposeUiTest.top(text: String) = onNodeWithText(text).getUnclippedBoundsInRoot().top

    @Test
    fun les_tuiles_vont_par_deux_sur_un_telephone() = runComposeUiTest {
        showGrid(width = 353)
        assertEquals(top("Médicament"), top("Température"))
    }

    @Test
    fun les_tuiles_passent_l_une_sous_l_autre_sur_un_petit_ecran() = runComposeUiTest {
        showGrid(width = 280)
        assertTrue(top("Médicament") < top("Température"))
    }
}
