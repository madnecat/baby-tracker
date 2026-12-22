package fr.candelaresi.serelina.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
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

    private fun ComposeUiTest.showGrid(width: Int, vararg titles: String, fontScale: Float = 1f) = setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, fontScale)) {
            SerelinaTheme {
                EntryTileGrid(Modifier.width(width.dp)) {
                    titles.forEach { EntryTile(Res.drawable.ic_biberon, it, {}, detail = "éveillée depuis 1 h 40") }
                }
            }
        }
    }

    private fun ComposeUiTest.bounds(text: String) = onNodeWithText(text).getUnclippedBoundsInRoot()

    private fun ComposeUiTest.assertColumns(expected: Int, first: String, second: String) =
        assertEquals(expected, if (bounds(first).top == bounds(second).top) 2 else 1)

    @Test
    fun les_tuiles_vont_par_deux_sur_un_telephone() = runComposeUiTest {
        showGrid(353, "Médicament", "Température")
        assertColumns(2, "Médicament", "Température")
    }

    @Test
    fun un_mot_trop_long_met_les_tuiles_l_une_sous_l_autre() = runComposeUiTest {
        showGrid(280, "Médicament", "Température")
        assertColumns(1, "Médicament", "Température")
    }

    @Test
    fun un_mot_allemand_trop_long_aussi_sur_un_telephone() = runComposeUiTest {
        showGrid(353, "Windel", "Nahrungsergänzungsmittel")
        assertColumns(1, "Windel", "Nahrungsergänzungsmittel")
    }

    @Test
    fun le_grand_texte_aussi() = runComposeUiTest {
        showGrid(353, "Médicament", "Température", fontScale = 2f)
        assertColumns(1, "Médicament", "Température")
    }

    @Test
    fun un_titre_de_plusieurs_mots_passe_a_la_ligne_et_la_tuile_voisine_grandit() = runComposeUiTest {
        val long = "Muttermilch portionsweise für später einfrieren"
        showGrid(353, "Windel", long)
        assertColumns(2, "Windel", long)
        assertEquals(bounds(long).height, bounds("Windel").height)
        assertTrue(bounds(long).height > 80.dp)
    }
}
