package fr.candelaresi.serelina.ui.invitation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.links.AppLink
import fr.candelaresi.serelina.ui.platform.FakeDevice
import fr.candelaresi.serelina.ui.platform.ScanResult
import fr.candelaresi.serelina.ui.platform.provideLanguage
import fr.candelaresi.serelina.ui.theme.Serelina
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class JoinScreenTest {
    @Test
    fun un_texte_sans_lien_est_refuse_et_un_lien_s_ouvre() = runComposeUiTest {
        val before = Locale.getDefault()
        var opened: AppLink? = null
        setContent {
            CompositionLocalProvider(provideLanguage("fr")) { SerelinaTheme { JoinScreen(FakeDevice(), {}) { opened = it } } }
        }
        val field = onNodeWithContentDescription("Lien d’invitation")
        onNodeWithText("Continuer").assertIsNotEnabled()
        field.performTextInput("bonjour")
        onNodeWithText("Continuer").performClick()
        onNodeWithText("Ce n’est pas un lien Serelina.").assertExists()
        assertNull(opened)

        field.performTextClearance()
        field.performTextInput("https://x.test/invitation#token=abc")
        onNodeWithText("Continuer").performClick()
        assertEquals(AppLink.Invitation("abc"), opened)
        Locale.setDefault(before)
    }

    @Test
    fun un_appareil_photo_refuse_le_dit() = runComposeUiTest {
        val before = Locale.getDefault()
        setContent {
            CompositionLocalProvider(provideLanguage("fr")) {
                SerelinaTheme { JoinScreen(FakeDevice(scanned = ScanResult.Unavailable), {}) {} }
            }
        }
        onNodeWithText("Scanner le QR code").performClick()
        onNodeWithText("L’appareil photo n’est pas accessible", substring = true).assertExists()
        Locale.setDefault(before)
    }
}
