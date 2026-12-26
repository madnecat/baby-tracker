package fr.candelaresi.serelina.ui.household

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test

/** Le Foyer et le congélateur, avec les données d'exemple. Les tests s'affichent en français ou en anglais selon la machine. */
@OptIn(ExperimentalTestApi::class)
class HouseholdScreensTest : ModelTest() {
    private fun onHousehold(width: Dp = 390.dp, test: suspend ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 1440, height = 2400) {
        setContent { Box(Modifier.requiredSize(width, 2400.dp)) { SampleMain(ThemeMode.Light, {}, onQuit = {}) } }
        onNode(isSelectable() and text("Foyer", "Household")).performClick()
        waitForIdle()
        test()
    }

    private fun text(french: String, english: String): SemanticsMatcher = hasText(french, substring = true) or hasText(english, substring = true)

    private fun ComposeUiTest.press(french: String, english: String = french) {
        onAllNodes(hasClickAction() and text(french, english)).onLast().performClick()
        waitForIdle()
    }

    @Test
    fun supprimer_un_enfant_demande_de_cocher_puis_ramene_au_foyer() = onHousehold {
        press("né le 2 mars", "2 Mar")
        press("Supprimer le profil", "Delete")
        val confirm = onNode(hasClickAction() and text("Supprimer définitivement", "Delete permanently"))
        confirm.assertIsNotEnabled()
        onNode(isToggleable() and text("Supprimer le profil", "Delete")).performClick()
        confirm.assertIsEnabled()
        confirm.performClick()
        waitForIdle()
        onNode(text("Ajouter un enfant", "Add a child")).assertIsDisplayed()
        onNode(hasClickAction() and hasText("Tom")).assertDoesNotExist()
    }

    @Test
    fun annuler_une_invitation_la_retire() = onHousehold {
        val pending = onNode(text("Invitation en attente", "Pending invitation"))
        pending.assertIsDisplayed()
        press("Annuler", "Cancel")
        pending.assertDoesNotExist()
    }

    /** Les fonctions prennent la place du profil, à droite de la liste, et « Retour » y ramène. */
    @Test
    fun sur_une_grande_fenetre_la_liste_reste_a_cote_des_fonctions() = onHousehold(1440.dp) {
        press("née le 14 sept", "14 Sep")
        press("Fonctions à la carte", "Features")
        onNode(isToggleable() and text("Sommeil", "Sleep")).assertIsDisplayed()
        onNode(text("Ajouter un enfant", "Add a child")).assertIsDisplayed()
        onAllNodes(hasClickAction() and hasText("Léa")).onLast().performClick()
        waitForIdle()
        onNode(text("Fonctions à la carte", "Features")).assertIsDisplayed()
    }

    @Test
    fun decongeler_sort_les_poches_et_annuler_les_remet() = onHousehold {
        press("Congélateur", "Freezer")
        press("Décongeler du lait", "Thaw some milk")
        press("Décongeler n°3 et n°4", "Thaw no")
        onNode(hasText("630", substring = true)).assertExists()
        press("Annuler", "Undo")
        onNode(hasText("820", substring = true)).assertIsDisplayed()
    }

    @Test
    fun jeter_une_poche_la_met_dans_l_historique() = onHousehold {
        press("Congélateur", "Freezer")
        onAllNodes(hasClickAction() and text("congelée le 2 août", "2 Aug")).onFirst().performClick()
        waitForIdle()
        press("Jeter cette poche", "Throw this bag")
        press("Jeter la poche", "Throw the bag away")
        onNode(hasText("720", substring = true)).assertIsDisplayed()
    }
}
