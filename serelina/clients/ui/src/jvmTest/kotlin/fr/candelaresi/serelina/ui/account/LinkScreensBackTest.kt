package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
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

private const val LINK = """{"email":"camille@example.test"}"""

/** On peut sortir d'un écran ouvert par un lien d'e-mail, dans chacun de ses états. */
@OptIn(ExperimentalTestApi::class)
class LinkScreensBackTest : ModelTest() {
    private var backs = 0

    @Test
    fun le_nouveau_mot_de_passe() = newPassword(FakeServer { json(LINK) }, "Enregistrer", "Save")

    @Test
    fun le_lien_de_mot_de_passe_expire() = newPassword(FakeServer { error(HttpStatusCode.Gone, "TOKEN_INVALID") }, "Lien expiré", "Link expired")

    @Test
    fun la_confirmation_en_attente() = confirmation(FakeServer { awaitCancellation() }, "Confirmation en cours…", "Confirming…")

    @Test
    fun la_confirmation_qui_demande_le_mot_de_passe() = confirmation(
        FakeServer { error(HttpStatusCode.BadRequest, "VALIDATION_FAILED", "password") },
        "Le mot de passe choisi à la création du compte.", "The password chosen when the account was created.",
    )

    @Test
    fun la_confirmation_expiree() =
        confirmation(FakeServer { error(HttpStatusCode.Gone, "TOKEN_INVALID") }, "Lien de confirmation expiré", "Confirmation link expired")

    @Test
    fun la_confirmation_en_panne() = confirmation(FakeServer { throw Error("hors ligne") }, "Réessayer", "Try again")

    @Test
    fun pendant_l_envoi_du_mot_de_passe_retour_attend_la_reponse() = runComposeUiTest {
        val server = FakeServer { json(LINK) }
        val model = NewPasswordModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        setContent { SerelinaTheme { NewPasswordScreen(model, { backs++ }, onChanged = {}, onNewLink = {}) } }
        waitForText("Enregistrer", "Save")
        server.answer = { awaitCancellation() }
        model.password.state.setTextAndPlaceCursorAtEnd("douze caracteres")
        model.save()
        waitUntil { model.sending }
        pressBack()
        assertEquals(0, backs)
    }

    private fun newPassword(server: FakeServer, french: String, english: String) = goesBack(french, english) {
        val model = remember { NewPasswordModel(AccountSession(server.client), SerelinaApi(server.client), "jeton") }
        NewPasswordScreen(model, { backs++ }, onChanged = {}, onNewLink = {})
    }

    private fun confirmation(server: FakeServer, french: String, english: String) = goesBack(french, english) {
        val model = remember { VerifyEmailModel(AccountSession(server.client), SerelinaApi(server.client), "jeton") }
        VerifyEmailScreen(model, { backs++ }, onVerified = {}, onResent = {}, onLogin = {}, onForgot = {})
    }

    /** [french], [english] : ce que seul cet état écrit, selon la langue de la machine. */
    private fun goesBack(french: String, english: String, screen: @Composable () -> Unit) = runComposeUiTest {
        setContent { SerelinaTheme { screen() } }
        waitForText(french, english)
        pressBack()
        assertEquals(1, backs)
    }

    private fun ComposeUiTest.waitForText(french: String, english: String) {
        waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(french) or hasText(english)).fetchSemanticsNodes().isNotEmpty() }
        // La fin du fondu : un seul « Retour » à l'écran.
        waitForIdle()
    }

    private fun ComposeUiTest.pressBack() = onNode(hasClickAction() and (hasText("Retour") or hasText("Back"))).performClick()
}
