package fr.candelaresi.serelina.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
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
import androidx.compose.ui.test.hasTextExactly
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test

private val Phone = 390.dp
private val Tablet = 768.dp
private val Computer = 1440.dp

/** La navigation, avec les données d'exemple de la page de démonstration. Les tests s'affichent en français ou en anglais selon la machine. */
@OptIn(ExperimentalTestApi::class)
class MainShellTest : ModelTest() {
    private var width by mutableStateOf(Phone)
    private val systemBack = DirectNavigationEventInput()

    private fun ComposeUiTest.show(from: Dp) {
        width = from
        setContent {
            LocalNavigationEventDispatcherOwner.current!!.navigationEventDispatcher.addInput(systemBack)
            Box(Modifier.requiredSize(width, 900.dp)) { SampleMain(ThemeMode.Light, {}, onQuit = {}) }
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

    /** Le + ou « Noter ». En anglais, « Log » est aussi le Journal, écrit sur la carte des dernières 24 h : d'où le texte exact. */
    private fun ComposeUiTest.log() = onNode(
        hasClickAction() and (hasContentDescription("Noter") or hasContentDescription("Log") or hasTextExactly("Noter") or hasTextExactly("Log")),
    )

    /** Le rappel d'une tétée en cours, hors d'Aujourd'hui. */
    private fun ComposeUiTest.reminder() = onNode(hasText("Tétée · gauche") or hasText("Breastfeed · left"))

    /** Le biberon d'hier : aujourd'hui, l'heure de la machine déciderait de ce qui est déjà noté. */
    private fun ComposeUiTest.openJournalEntry() {
        tab("Journal", "Journal").performClick()
        onNode(hasClickAction() and (hasContentDescription("Avant") or hasContentDescription("Earlier"))).performClick()
        onNode(isSelectable() and (hasTextExactly("Repas") or hasTextExactly("Feeds"))).performClick()
        onNode(hasClickAction() and hasText("120", substring = true)).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.journalList() = onNode(hasText("Ajouter après coup") or hasText("Add a missed entry"))

    private fun ComposeUiTest.entryAuthor() = onNode(hasText("noté par ", substring = true) or hasText("logged by ", substring = true))

    private fun ComposeUiTest.breastMilk() = onNode(isSelectable() and (hasText("Lait maternel") or hasText("Breast milk")))

    private fun ComposeUiTest.openBottle() {
        log().performClick()
        onNode(hasText("Biberon") or hasText("Bottle")).performClick()
    }

    private fun ComposeUiTest.logTile() = onNode(hasText("Temps sur le ventre") or hasText("Tummy time"))

    /** Une ligne des Réglages. */
    private fun ComposeUiTest.appearance() = onNode(hasClickAction() and (hasText("Apparence") or hasText("Appearance")))

    /** Par l'avatar : à appeler en largeur de téléphone ou de tablette. */
    private fun ComposeUiTest.openSettings() {
        onNode(hasContentDescription("Léa", substring = true) and hasClickAction()).performClick()
        onNode(hasText("Réglages") or hasText("Settings")).performClick()
        // La feuille descend avant de laisser la place.
        waitForIdle()
    }

    @Test
    fun un_detail_prend_tout_l_ecran_du_telephone_et_le_retour_ramene_a_la_liste() = onLargeWindow {
        show(Phone)
        openJournalEntry()
        entryAuthor().assertIsDisplayed()
        journalList().assertDoesNotExist()
        back()
        entryAuthor().assertDoesNotExist()
        journalList().assertIsDisplayed()
    }

    @Test
    fun chaque_onglet_garde_son_ecran_et_le_toucher_deux_fois_ramene_au_premier() = onLargeWindow {
        show(Phone)
        openJournalEntry()
        tab("Tendances", "Trends").performClick()
        onNode(hasText("Sommeil par jour") or hasText("Sleep per day")).assertIsDisplayed()
        tab("Journal", "Journal").performClick()
        entryAuthor().assertIsDisplayed()
        tab("Journal", "Journal").performClick()
        entryAuthor().assertDoesNotExist()
    }

    @Test
    fun sur_telephone_les_reglages_cachent_la_barre_d_onglets_et_le_retour_la_ramene() = onLargeWindow {
        show(Phone)
        tab("Journal", "Journal").performClick()
        openSettings()
        tab("Tendances", "Trends").assertDoesNotExist()
        back()
        tab("Tendances", "Trends").assertIsDisplayed()
        journalList().assertExists()
    }

    @Test
    fun quitter_les_reglages_par_le_rail_ne_les_rouvre_pas_en_revenant() = onLargeWindow {
        show(Tablet)
        tab("Journal", "Journal").performClick()
        openSettings()
        appearance().assertExists()
        tab("Tendances", "Trends").performClick()
        tab("Journal", "Journal").performClick()
        appearance().assertDoesNotExist()
        journalList().assertExists()
    }

    @Test
    fun ouvrir_un_pliant_met_le_detail_a_cote_de_la_liste_sans_rien_perdre() = onLargeWindow {
        show(Phone)
        openJournalEntry()
        breastMilk().performClick()
        resize(Tablet)
        tab("Journal", "Journal").assertIsSelected()
        entryAuthor().assertIsDisplayed()
        journalList().assertIsDisplayed()
        breastMilk().assertIsSelected()
        resize(Phone)
        journalList().assertDoesNotExist()
        breastMilk().assertIsSelected()
    }

    @Test
    fun la_saisie_en_cours_passe_de_la_feuille_au_panneau_et_revient() = onLargeWindow {
        show(Phone)
        openBottle()
        onNodeWithText("+10").performClick()
        onNodeWithText("130", substring = true).assertIsDisplayed()
        listOf(Tablet, Computer, Phone).forEach {
            resize(it)
            onNodeWithText("130", substring = true).assertIsDisplayed()
        }
    }

    /** Sur Android, plier ou déplier recrée tout l'écran : il ne reste que ce qui a été sauvegardé. */
    @Test
    fun la_saisie_en_cours_survit_a_un_ecran_recree() = onLargeWindow {
        var saved by mutableStateOf<SaveableStateRegistry?>(SaveableStateRegistry(restoredValues = null) { true })
        setContent {
            saved?.let {
                CompositionLocalProvider(LocalSaveableStateRegistry provides it) {
                    Box(Modifier.requiredSize(width, 900.dp)) { SampleMain(ThemeMode.Light, {}, onQuit = {}) }
                }
            }
        }
        openBottle()
        onNodeWithText("+10").performClick()
        val values = runOnIdle { saved!!.performSave() }
        saved = null
        waitForIdle()
        width = Tablet
        saved = SaveableStateRegistry(restoredValues = values) { true }
        onNodeWithText("130", substring = true).assertIsDisplayed()
    }

    @Test
    fun une_saisie_fermee_ne_revient_pas_a_la_suivante() = onLargeWindow {
        show(Tablet)
        repeat(2) {
            openBottle()
            onNodeWithText("120", substring = true).assertIsDisplayed()
            onNodeWithText("+10").performClick()
            back()
        }
    }

    @Test
    fun le_retour_ferme_le_panneau_avant_l_ecran() = onLargeWindow {
        show(Phone)
        tab("Foyer", "Household").performClick()
        onNodeWithText("Maman").performClick()
        resize(Computer)
        tab("Tendances", "Trends").performClick()
        log().performClick()
        // En large, l'écran reste utilisable à côté du panneau. Le Foyer, affiché après, a lui aussi un retour possible.
        tab("Foyer", "Household").performClick()
        logTile().assertIsDisplayed()
        back()
        logTile().assertDoesNotExist()
        onNode(hasText("Retirer du foyer") or hasText("Remove from the household")).assertIsDisplayed()
    }

    @Test
    fun un_aidant_n_a_ni_onglets_ni_parents_mais_garde_les_reglages() = onLargeWindow {
        show(Phone)
        openSettings()
        onNodeWithText("Aidant").performScrollTo().performClick()
        tab("Journal", "Journal").assertDoesNotExist()
        log().assertDoesNotExist()
        back()
        listOf(Phone, Tablet, Computer).forEach {
            resize(it)
            log().assertIsDisplayed()
        }
        onNode(hasContentDescription("Léa", substring = true) and hasClickAction()).performClick()
        onNodeWithText("Tom").assertIsDisplayed()
        onNodeWithText("Maman").assertDoesNotExist()
        onNode(hasText("Réglages") or hasText("Settings")).assertIsDisplayed()
    }

    @Test
    fun le_rappel_du_minuteur_suit_partout_sauf_dans_aujourd_hui() = onLargeWindow {
        show(Phone)
        openSettings()
        onNodeWithText("Un").performScrollTo().performClick()
        listOf(Phone, Tablet, Computer).forEach {
            resize(it)
            reminder().assertIsDisplayed()
        }
        // Les Réglages sont restés ouverts dans Aujourd'hui : le rappel mène quand même à son premier écran.
        tab("Journal", "Journal").performClick()
        reminder().performClick()
        reminder().assertDoesNotExist()
        onNode(hasTextExactly("Tétée en cours") or hasTextExactly("Breastfeeding")).assertIsDisplayed()
    }
}
