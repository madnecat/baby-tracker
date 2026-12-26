package fr.candelaresi.serelina.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.ui.api.MemoryTokenStore
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.me
import fr.candelaresi.serelina.ui.api.session
import fr.candelaresi.serelina.ui.api.unauthenticated
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.platform.FakeDevice
import fr.candelaresi.serelina.ui.platform.MemorySettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import fr.candelaresi.serelina.ui.showcase.SampleMain
import fr.candelaresi.serelina.ui.theme.ThemeMode
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.HttpStatusCode
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Changer de langue réécrit tout l'écran, sans rien recréer : ni l'écran ouvert, ni un envoi en cours. */
@OptIn(ExperimentalTestApi::class)
class LanguageTest : ModelTest() {
    private val before = Locale.getDefault()

    @AfterTest
    fun restore() = Locale.setDefault(before)

    private fun ComposeUiTest.press(text: String) {
        onAllNodes(hasClickAction() and hasText(text)).onLast().performClick()
        waitForIdle()
    }

    @Test
    fun la_langue_se_change_sur_place() = runDesktopComposeUiTest(width = 768, height = 1600) {
        var chosen by mutableStateOf(AppLanguage.English)
        setContent { WithLanguage(chosen, { chosen = it }) { language -> SampleMain(ThemeMode.Light, {}, language = language, onQuit = {}) } }
        onNode(hasContentDescription("Léa", substring = true) and hasClickAction()).performClick()
        press("Settings")
        press("Language")
        press("Français")
        // Le titre, la liste à côté, la barre d'onglets, et le même réglage encore ouvert.
        onNodeWithText("Réglages").assertIsDisplayed()
        onNodeWithText("Plage de nuit").assertIsDisplayed()
        onNodeWithText("Tendances").assertIsDisplayed()
        onAllNodesWithText("Langue").onLast().assertIsDisplayed()
        onNodeWithText("Settings").assertDoesNotExist()
    }

    /** L'app est en anglais, le compte en français : la langue change avant que le formulaire ait sa réponse. */
    @Test
    fun se_connecter_a_un_compte_d_une_autre_langue_ouvre_les_onglets() = runDesktopComposeUiTest(width = 390, height = 1200) {
        val settings = MemorySettings().apply { write(SettingKeys.LANGUAGE, "en") }
        var logins = 0
        val platform = AppPlatform("https://api.example.test", testBuild = false, clientName = null, MemoryTokenStore(), settings, FakeDevice()) {
            HttpClient(
                MockEngine { request ->
                    when (request.url.encodedPath.substringAfter("/v1")) {
                        ApiPaths.AUTH_LOGIN.substringAfter("/v1") -> {
                            logins++
                            session("jeton")
                        }
                        ApiPaths.ME.substringAfter("/v1") -> if (logins == 0) unauthenticated() else me()
                        else -> error(HttpStatusCode.ServiceUnavailable, "INTERNAL")
                    }
                },
            )
        }
        setContent { SerelinaApp(platform) }
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasClickAction() and hasText("Log in")).fetchSemanticsNodes().isNotEmpty() }
        press("Log in")
        onAllNodes(hasSetTextAction())[0].performTextInput("camille@example.test")
        onAllNodes(hasSetTextAction())[1].performTextInput("douze caracteres")
        onAllNodes(hasClickAction() and hasText("Log in")).onLast().performScrollTo()
        press("Log in")
        // Pas la barre d'onglets : elle perd ses noms la nuit, et la plage du foyer n'est pas connue ici, donc l'heure du test compterait.
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Aucun enfant pour l’instant").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(1, logins)
    }
}
