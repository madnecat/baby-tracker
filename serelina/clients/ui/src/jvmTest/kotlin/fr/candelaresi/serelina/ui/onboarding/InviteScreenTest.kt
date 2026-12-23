package fr.candelaresi.serelina.ui.onboarding

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.CreateInvitationResponse
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.platform.FakeDevice
import fr.candelaresi.serelina.ui.platform.provideLanguage
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import io.ktor.http.HttpStatusCode
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

private const val LINK = "https://app.example.test/invitation#token=abc"

@OptIn(ExperimentalTestApi::class)
class InviteScreenTest {
    private val before = Locale.getDefault()
    private val server = FakeServer {
        json(ApiJson.encodeToString(CreateInvitationResponse("inv-1", LINK, "parent", "2026-09-09T00:00:00Z")), HttpStatusCode.Created)
    }

    @AfterTest
    fun restore() = Locale.setDefault(before)

    private fun touch(button: String, language: String, device: FakeDevice, done: () -> Boolean) = runComposeUiTest {
        val model = InviteModel(SerelinaApi(server.client), "foyer-1")
        setContent {
            CompositionLocalProvider(provideLanguage(language)) {
                SerelinaTheme { InviteScreen(model, device, "Camille", firstSteps = true, {}, {}) }
            }
        }
        waitUntil { model.invitation != null }
        waitUntil { onAllNodes(hasText(button)).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText(button).performClick()
        waitUntil { done() }
    }

    @Test
    fun le_message_partage_est_dans_la_langue_de_l_app() {
        val french = FakeDevice()
        touch("Partager le lien", "fr", french) { french.shared.isNotEmpty() }
        assertEquals(
            "Camille propose de rejoindre son foyer sur Serelina, l’app pour suivre bébé à plusieurs. " +
                "Le lien est valable 7 jours et ne sert qu’une fois\u00A0:\n$LINK",
            french.shared.single(),
        )

        val english = FakeDevice()
        touch("Share the link", "en", english) { english.shared.isNotEmpty() }
        assertEquals(
            "Camille invites you to join their household on Serelina, the app for keeping track of a baby together. " +
                "The link is valid for 7 days and works only once:\n$LINK",
            english.shared.single(),
        )
    }

    @Test
    fun sans_feuille_de_partage_le_lien_est_copie_seul() {
        val device = FakeDevice(canShare = false)
        touch("Copier le lien", "fr", device) { device.copied.isNotEmpty() }
        assertEquals(LINK, device.copied.single())
    }
}
