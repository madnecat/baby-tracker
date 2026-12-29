package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performFirstLinkClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.components.Checkbox
import fr.candelaresi.serelina.ui.platform.AppLanguage
import fr.candelaresi.serelina.ui.platform.provideLanguage
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

private val TERMS = LegalPage.Terms.url(AppLanguage.French)

@OptIn(ExperimentalTestApi::class)
class SignupScreenTest {
    @Test
    fun le_bouton_attend_les_champs_et_les_deux_cases() = runComposeUiTest {
        val before = Locale.getDefault()
        val model = SignupModel(AccountSession(FakeServer { respond("", HttpStatusCode.Accepted) }.client), null)
        setContent {
            CompositionLocalProvider(provideLanguage("fr")) { SerelinaTheme { SignupScreen("", model, {}, {}) } }
        }
        val submit = onNodeWithText("Créer le compte")
        onNodeWithContentDescription("Prénom").performTextInput("Camille")
        onNodeWithContentDescription("E-mail").performTextInput("camille@example.test")
        onNodeWithContentDescription("Mot de passe").performTextInput("douze caracteres")
        submit.assertIsNotEnabled()
        onNodeWithText("données de santé", substring = true).performScrollTo().performClick()
        submit.assertIsNotEnabled()
        // Sur la case : au milieu de cette ligne, il peut y avoir le lien.
        onNodeWithText("j’accepte les conditions", substring = true).performScrollTo().performTouchInput { click(centerLeft + Offset(20f, 0f)) }
        submit.assertIsEnabled()
        Locale.setDefault(before)
    }

    @Test
    fun toucher_un_lien_l_ouvre_sans_cocher() = runComposeUiTest {
        var checked = false
        val opened = mutableListOf<String>()
        val handler = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        setContent {
            CompositionLocalProvider(LocalUriHandler provides handler) {
                SerelinaTheme { Checkbox(linked("conditions", "conditions", TERMS), false, { checked = it }, longText = true) }
            }
        }
        onNodeWithText("conditions").performFirstLinkClick()
        assertEquals(listOf(TERMS), opened)
        assertFalse(checked)
        // Un appui sur le texte même du lien, comme un doigt : il n'est pas pris par la ligne.
        onNodeWithText("conditions", useUnmergedTree = true).performTouchInput { click(centerLeft + Offset(5f, 0f)) }
        assertEquals(2, opened.size)
        assertFalse(checked)
    }
}
