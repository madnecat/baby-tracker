package fr.candelaresi.serelina.ui.account

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.theme.SerelinaTheme
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.awaitCancellation

/** On peut sortir d'un écran ouvert par un lien d'e-mail, dans chacun de ses états. */
@OptIn(ExperimentalTestApi::class)
class LinkScreensBackTest : ModelTest() {
    private var backs = 0

    @Test
    fun le_nouveau_mot_de_passe() = newPassword(FakeServer { json("""{"email":"camille@example.test"}""") })

    @Test
    fun le_lien_de_mot_de_passe_expire() = newPassword(FakeServer { error(HttpStatusCode.Gone, "TOKEN_INVALID") })

    @Test
    fun la_confirmation_en_attente() = confirmation(FakeServer { awaitCancellation() })

    @Test
    fun la_confirmation_qui_demande_le_mot_de_passe() = confirmation(FakeServer { error(HttpStatusCode.BadRequest, "VALIDATION_FAILED", "password") })

    @Test
    fun la_confirmation_expiree() = confirmation(FakeServer { error(HttpStatusCode.Gone, "TOKEN_INVALID") })

    @Test
    fun la_confirmation_en_panne() = confirmation(FakeServer { throw Error("hors ligne") })

    private fun newPassword(server: FakeServer) = goesBack {
        val model = remember { NewPasswordModel(AccountSession(server.client), SerelinaApi(server.client), "jeton") }
        NewPasswordScreen(model, { backs++ }, onChanged = {}, onNewLink = {})
    }

    private fun confirmation(server: FakeServer) = goesBack {
        val model = remember { VerifyEmailModel(AccountSession(server.client), SerelinaApi(server.client), "jeton") }
        VerifyEmailScreen(model, { backs++ }, onVerified = {}, onResent = {}, onLogin = {}, onForgot = {})
    }

    private fun goesBack(screen: @Composable () -> Unit) = runComposeUiTest {
        setContent { SerelinaTheme { screen() } }
        waitForIdle()
        pressBack()
        assertEquals(1, backs)
    }

    private fun ComposeUiTest.pressBack() = onNode(hasClickAction() and (hasText("Retour") or hasText("Back"))).performClick()
}
