package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import fr.candelaresi.serelina.ui.provisional.ProvisionalMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test

private val Phone = 390.dp
private val Tablet = 768.dp
private val Computer = 1440.dp

/** La navigation, avec ses écrans provisoires. Les tests s'affichent en français ou en anglais selon la machine. */
@OptIn(ExperimentalTestApi::class)
class MainShellTest {
    private var width by mutableStateOf(Phone)
    private val systemBack = DirectNavigationEventInput()

    private fun ComposeUiTest.show(from: Dp) {
        width = from
        setContent {
            LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher.addInput(systemBack)
            Box(Modifier.requiredSize(width, 900.dp)) { ProvisionalMain(ThemeMode.Light, {}, {}) }
        }
    }

    /** Une fenêtre qui contient la plus grande taille testée : au-delà du bord, un clic serait refusé. */
    private fun onLargeWindow(test: suspend ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width = 1440, height = 900) { test() }

    private fun ComposeUiTest.resize(to: Dp) {
        width = to
        waitForIdle()
    }

    private fun ComposeUiTest.back() {
        runOnIdle { systemBack.backCompleted() }
        waitForIdle()
    }

    private fun ComposeUiTest.tab(french: String, english: String): SemanticsNodeInteraction =
        onNode(isSelectable() and (hasText(french) or hasText(english)))

    private fun ComposeUiTest.log() = onNode(
        hasClickAction() and (hasContentDescription("Noter") or hasContentDescription("Log") or hasText("Noter") or hasText("Log")),
    )

    @Test
    fun un_detail_prend_tout_l_ecran_du_telephone_et_le_retour_ramene_a_la_liste() = onLargeWindow {
        show(Phone)
        tab("Journal", "Journal").performClick()
        onNodeWithText("Vitamine D").performClick()
        onNodeWithText("notée par Thomas").assertIsDisplayed()
        onNodeWithText("09:30").assertDoesNotExist()
        back()
        onNodeWithText("notée par Thomas").assertDoesNotExist()
        onNodeWithText("09:30").assertIsDisplayed()
    }

    @Test
    fun chaque_onglet_garde_son_ecran_et_le_toucher_deux_fois_ramene_au_premier() = onLargeWindow {
        show(Phone)
        tab("Journal", "Journal").performClick()
        onNodeWithText("Vitamine D").performClick()
        tab("Tendances", "Trends").performClick()
        onNodeWithText("Graphique d’exemple 1").assertIsDisplayed()
        tab("Journal", "Journal").performClick()
        onNodeWithText("notée par Thomas").assertIsDisplayed()
        tab("Journal", "Journal").performClick()
        onNodeWithText("notée par Thomas").assertDoesNotExist()
    }

    @Test
    fun ouvrir_un_pliant_met_le_detail_a_cote_de_la_liste_sans_rien_perdre() = onLargeWindow {
        show(Phone)
        tab("Journal", "Journal").performClick()
        onNodeWithText("Vitamine D").performClick()
        onNodeWithText("Rassasiée").performClick()
        resize(Tablet)
        tab("Journal", "Journal").assertIsSelected()
        onNodeWithText("notée par Thomas").assertIsDisplayed()
        onNodeWithText("09:30").assertIsDisplayed()
        onNodeWithText("Rassasiée").assertIsSelected()
        resize(Phone)
        onNodeWithText("09:30").assertDoesNotExist()
        onNodeWithText("Rassasiée").assertIsSelected()
    }

    @Test
    fun la_saisie_en_cours_passe_de_la_feuille_au_panneau_et_revient() = onLargeWindow {
        show(Phone)
        log().performClick()
        onNodeWithText("Biberon").performClick()
        onNodeWithText("+10").performClick()
        onNodeWithText("130", substring = true).assertIsDisplayed()
        listOf(Tablet, Computer, Phone).forEach {
            resize(it)
            onNodeWithText("130", substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun le_retour_ferme_le_panneau_avant_l_ecran() = onLargeWindow {
        show(Computer)
        tab("Foyer", "Household").performClick()
        log().performClick()
        onNodeWithText("Tummy time").assertIsDisplayed()
        // En large, l'écran reste utilisable à côté du panneau.
        tab("Journal", "Journal").performClick()
        onNodeWithText("Tummy time").assertIsDisplayed()
        back()
        onNodeWithText("Tummy time").assertDoesNotExist()
        tab("Journal", "Journal").assertIsSelected()
    }

    @Test
    fun un_aidant_n_a_ni_onglets_ni_parents_mais_garde_les_reglages() = onLargeWindow {
        show(Phone)
        onNode(hasContentDescription("Léa", substring = true) and hasClickAction()).performClick()
        onNodeWithText("Réglages").performClick()
        onNodeWithText("Aidant").performClick()
        tab("Journal", "Journal").assertDoesNotExist()
        listOf(Phone, Tablet, Computer).forEach {
            resize(it)
            log().assertIsDisplayed()
        }
        back()
        onNode(hasContentDescription("Nounou", substring = true) and hasClickAction()).performClick()
        onNodeWithText("Tom").assertIsDisplayed()
        onNodeWithText("Maman").assertDoesNotExist()
        onNodeWithText("Réglages").assertIsDisplayed()
    }

    @Test
    fun le_rappel_du_minuteur_suit_partout_sauf_dans_aujourd_hui() = onLargeWindow {
        show(Phone)
        onNode(hasContentDescription("Léa", substring = true) and hasClickAction()).performClick()
        onNodeWithText("Réglages").performClick()
        onNodeWithText("Un").performClick()
        listOf(Phone, Tablet, Computer).forEach {
            resize(it)
            onNodeWithText("Tétée · gauche").assertIsDisplayed()
        }
        onNodeWithText("Tétée · gauche").performClick()
        onNodeWithText("Tétée · gauche").assertDoesNotExist()
        onNodeWithText("Tétée · gauche (minuteur d’exemple)").assertIsDisplayed()
    }
}
