package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import fr.candelaresi.serelina.ui.household.HouseholdRig
import kotlin.test.Test

/** Le congélateur, avec les données d'exemple. */
@OptIn(ExperimentalTestApi::class)
class FreezerScreensTest : HouseholdRig() {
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

    @Test
    fun la_ligne_qui_se_deplie_le_dit() = onHousehold {
        press("Congélateur", "Freezer")
        val history = onNode(hasClickAction() and text("Tout l’historique", "Full history"))
        history.assert(hasStateDescription("replié") or hasStateDescription("collapsed"))
        history.performClick()
        waitForIdle()
        onNode(hasStateDescription("déplié") or hasStateDescription("expanded")).assertExists()
    }
}
