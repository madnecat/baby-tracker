package fr.candelaresi.serelina.ui.log

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test

/** Les feuilles de saisie, avec les données d'exemple. En français ou en anglais selon la machine. */
@OptIn(ExperimentalTestApi::class)
class LogSheetsTest {
    private fun onPhone(test: suspend ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 390, height = 900) {
        setContent { Box(Modifier.requiredSize(390.dp, 900.dp)) { SampleMain(ThemeMode.Light, {}, onQuit = {}) } }
        onNode(hasClickAction() and (hasContentDescription("Noter") or hasContentDescription("Log"))).performClick()
        test()
    }

    private fun ComposeUiTest.text(french: String, english: String): SemanticsNodeInteraction = onNode(hasText(french) or hasText(english))

    /** Une tuile, une ligne, une pastille : derrière la feuille, Aujourd'hui écrit parfois le même mot. */
    private fun ComposeUiTest.tap(french: String, english: String) = onNode(hasClickAction() and (hasText(french) or hasText(english))).performClick()

    private fun ComposeUiTest.button(french: String, english: String): SemanticsNodeInteraction =
        onNode(hasClickAction() and (hasTextExactly(french) or hasTextExactly(english)))

    @Test
    fun une_couche_s_enregistre_une_fois_son_contenu_choisi() = onPhone {
        tap("Couche", "Nappy")
        val save = button("Enregistrer", "Save")
        save.assertIsNotEnabled()
        text("Consistance (facultatif)", "Consistency (optional)").assertDoesNotExist()
        tap("Selles", "Dirty")
        text("Consistance (facultatif)", "Consistency (optional)").assertIsDisplayed()
        save.assertIsEnabled().performClick()
        waitForIdle()
        save.assertDoesNotExist()
    }

    @Test
    fun une_tetee_demarre_du_cote_touche_puis_demande_comment_elle_s_est_passee() = onPhone {
        tap("Tétée", "Breastfeed")
        tap("Droite", "Right")
        waitForIdle()
        text("Tétée en cours", "Breastfeeding").assertIsDisplayed()
        button("Arrêter", "Stop").performClick()
        text("Tétée enregistrée", "Breastfeed saved").assertIsDisplayed()
        // Rien à choisir : la tétée est déjà enregistrée.
        button("Enregistrer", "Save").performClick()
        waitForIdle()
        text("Tétée enregistrée", "Breastfeed saved").assertDoesNotExist()
    }

    @Test
    fun donner_note_la_dose_et_s_annule() = onPhone {
        tap("Médicament", "Medicine")
        onAllNodes(hasTextExactly("Donner") or hasTextExactly("Give"))[0].performClick()
        button("Annuler", "Undo").assertIsDisplayed().performClick()
        waitForIdle()
        button("Annuler", "Undo").assertDoesNotExist()
    }

    @Test
    fun trop_tot_previent_puis_laisse_noter_une_dose_deja_donnee() = onPhone {
        tap("Médicament", "Medicine")
        tap("Ibuprofène", "Ibuprofen")
        button("Ne pas donner", "Do not give").assertIsDisplayed()
        button("Noter une dose déjà donnée", "Log a dose already given").performClick()
        button("Choisir l’heure", "Choose the time").performScrollTo().assertIsNotEnabled()
        tap("−1\u00A0h", "−1\u00A0h")
        button("Enregistrer la dose", "Save the dose").performScrollTo().assertIsEnabled().performClick()
        waitForIdle()
        button("Enregistrer la dose", "Save the dose").assertDoesNotExist()
    }

    @Test
    fun une_poche_enregistree_montre_le_numero_a_ecrire() = onPhone {
        text("Congeler une poche", "Freeze a bag").performScrollTo().performClick()
        button("Enregistrer la poche", "Save the bag").performScrollTo().performClick()
        text("Écrivez", "Write").assertIsDisplayed()
        button("Terminé", "Done").performClick()
        waitForIdle()
        text("Écrivez", "Write").assertDoesNotExist()
    }

    @Test
    fun le_nombre_affiche_est_celui_qui_s_enregistre() = onPhone {
        tap("Biberon", "Bottle")
        val amount = onNode(hasSetTextAction())
        val save = button("Enregistrer", "Save")
        amount.performClick()
        amount.performTextReplacement("1200")
        // Trop grand : la frappe est refusée.
        amount.assert(!hasText("1200"))
        amount.performTextReplacement("")
        save.assertIsNotEnabled()
        amount.performTextReplacement("80")
        save.assertIsEnabled()
    }
}
