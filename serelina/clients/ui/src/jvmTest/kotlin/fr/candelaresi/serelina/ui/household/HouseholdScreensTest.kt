package fr.candelaresi.serelina.ui.household

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import kotlin.test.Test

/** Le Foyer, avec les données d'exemple. */
@OptIn(ExperimentalTestApi::class)
class HouseholdScreensTest : HouseholdRig() {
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
}
