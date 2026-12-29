package fr.candelaresi.serelina.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.platform.APP_VERSION
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import kotlin.test.Test
import kotlin.test.assertEquals

/** Les Réglages de la page de démonstration. En français ou en anglais selon la machine. */
@OptIn(ExperimentalTestApi::class)
class SettingsScreensTest : ModelTest() {
    private var mode = ThemeMode.Light

    private fun onSettings(width: Dp = 390.dp, test: suspend ComposeUiTest.() -> Unit) = runDesktopComposeUiTest(width = 1440, height = 2400) {
        setContent { Box(Modifier.requiredSize(width, 2400.dp)) { SampleMain(ThemeMode.Light, { mode = it }, onQuit = {}) } }
        onNode(hasContentDescription("Léa", substring = true) and hasClickAction()).performClick()
        press("Réglages", "Settings")
        test()
    }

    private fun text(french: String, english: String) = hasText(french) or hasText(english)

    private fun ComposeUiTest.press(french: String, english: String) {
        onAllNodes(hasClickAction() and text(french, english)).onLast().performClick()
        waitForIdle()
    }

    @Test
    fun l_apparence_choisie_s_applique_et_se_lit_dans_la_liste() = onSettings(768.dp) {
        press("Apparence", "Appearance")
        press("Sombre", "Dark")
        assertEquals(ThemeMode.Dark, mode)
        onNode(hasClickAction() and text("Apparence", "Appearance") and text("Sombre", "Dark")).assertIsDisplayed()
    }

    @Test
    fun un_aidant_n_a_ni_plage_de_nuit_ni_export() = onSettings {
        press("Aidant", "Aidant")
        onNode(text("Plage de nuit", "Night hours")).assertDoesNotExist()
        press("Données et confidentialité", "Data and privacy")
        onNode(text("Consentement santé", "Health data consent")).assertIsDisplayed()
        onNode(text("Exporter", "Export")).assertDoesNotExist()
    }

    @Test
    fun retirer_son_consentement_mene_a_la_suppression_du_compte() = onSettings {
        press("Données et confidentialité", "Data and privacy")
        press("Consentement santé", "Health data consent")
        press("Continuer vers la suppression du compte", "Continue to account deletion")
        onNode(text("Ce qui sera supprimé", "What will be deleted")).assertIsDisplayed()
        onNode(hasClickAction() and text("Supprimer mon compte", "Delete my account")).assertIsNotEnabled()
    }

    @Test
    fun a_propos_montre_les_deux_versions() = onSettings {
        press("À propos", "About")
        onNode(text("Version de l’app : $APP_VERSION", "App version $APP_VERSION")).assertIsDisplayed()
        onNode(text("Version du serveur : $APP_VERSION", "Server version $APP_VERSION")).assertIsDisplayed()
        onNode(hasClickAction() and text("Mentions légales", "Legal notice")).assertIsDisplayed()
    }
}
