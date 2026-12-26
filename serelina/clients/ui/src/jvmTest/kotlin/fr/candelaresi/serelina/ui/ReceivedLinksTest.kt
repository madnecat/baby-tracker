package fr.candelaresi.serelina.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.ui.api.MemoryTokenStore
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.unauthenticated
import fr.candelaresi.serelina.ui.links.ReceivedLinks
import fr.candelaresi.serelina.ui.platform.AppPlatform
import fr.candelaresi.serelina.ui.platform.FakeDevice
import fr.candelaresi.serelina.ui.platform.MemorySettings
import fr.candelaresi.serelina.ui.platform.SettingKeys
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.http.HttpStatusCode
import kotlin.test.Test

/** Un lien d'e-mail ouvre son écran, que l'app soit fermée ou déjà ouverte. */
@OptIn(ExperimentalTestApi::class)
class ReceivedLinksTest : ModelTest() {
    private val links = ReceivedLinks()

    private fun platform() = AppPlatform(
        "https://api.example.test", testBuild = false, clientName = null, MemoryTokenStore(),
        MemorySettings().apply { write(SettingKeys.LANGUAGE, "en") }, FakeDevice(), links,
    ) {
        HttpClient(
            MockEngine { request ->
                when (request.url.encodedPath) {
                    ApiPaths.ME -> unauthenticated()
                    ApiPaths.INVITATIONS_INSPECT -> error(HttpStatusCode.Gone, "INVITATION_INVALID")
                    else -> error(HttpStatusCode.BadRequest, "TOKEN_INVALID")
                }
            },
        )
    }

    private fun ComposeUiTest.waitForText(text: String) =
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun un_lien_recu_avant_l_affichage_ouvre_son_ecran() = runDesktopComposeUiTest(width = 390, height = 900) {
        links.receive("https://app.example.test/reset-password#token=vieux")
        setContent { SerelinaApp(platform()) }
        waitForText("Link expired")
    }

    @Test
    fun un_lien_recu_l_app_ouverte_ouvre_son_ecran() = runDesktopComposeUiTest(width = 390, height = 900) {
        setContent { SerelinaApp(platform()) }
        waitForText("Log in")
        links.receive("https://app.example.test/forgot-password")
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size == 1 }
        links.receive("https://app.example.test/invitation#token=vieille")
        waitForText("Invitation expired")
    }
}
