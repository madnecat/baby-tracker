package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

@OptIn(ExperimentalCoroutinesApi::class)
class AccountModelsTest : ModelTest() {
    @Test
    fun un_mot_de_passe_trop_court_n_envoie_rien() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.Accepted) }
        val model = SignupModel(AccountSession(server.client), invitation = null)
        model.password.state.setTextAndPlaceCursorAtEnd("court")
        model.signup("Camille", "camille@example.test", "fr", healthConsent = true, termsAccepted = true)
        assertTrue(model.password.triedTooShort)
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun l_inscription_rend_l_adresse_sans_les_espaces() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.Accepted) }
        val model = SignupModel(AccountSession(server.client), invitation = "jeton")
        model.password.state.setTextAndPlaceCursorAtEnd("douze caracteres")
        model.signup("Camille", "  camille@example.test ", "fr", healthConsent = true, termsAccepted = true)
        await { !model.sending }
        assertEquals("camille@example.test", model.done)
        // La version des textes acceptés part avec l'inscription.
        assertTrue("\"consentVersion\":\"$LEGAL_VERSION\"" in (server.requests.single().body as TextContent).text)
    }

    @Test
    fun le_renvoi_attend_une_minute_puis_recommence_a_attendre() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.Accepted) }
        val model = ConfirmEmailModel(SerelinaApi(server.client), "camille@example.test")
        model.resend()
        assertTrue(server.requests.isEmpty())

        advanceTimeBy(60_001)
        assertEquals(0, model.emailResend.wait.seconds)
        model.resend()
        while (model.sending) yield()
        assertEquals(1, server.requests.size)
        assertTrue(model.emailResend.resent)
        assertEquals(60, model.emailResend.wait.seconds)
    }

    @Test
    fun sans_e_mail_parti_le_renvoi_est_possible_tout_de_suite() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.Accepted) }
        val model = ConfirmEmailModel(SerelinaApi(server.client), "camille@example.test", sent = false)
        assertEquals(0, model.emailResend.wait.seconds)
        assertFalse(model.resentOnce)

        model.resend()
        while (model.sending) yield()
        assertEquals(1, server.requests.size)
        assertTrue(model.resentOnce)
        assertEquals(60, model.emailResend.wait.seconds)
    }

    @Test
    fun un_renvoi_qui_echoue_se_retente_tout_de_suite() = runTest {
        val server = FakeServer { throw Error("hors ligne") }
        val model = ResetLinkSentModel(SerelinaApi(server.client), "camille@example.test")
        advanceTimeBy(60_001)
        model.resend()
        await { !model.sending }
        assertFalse(model.emailResend.resent)
        assertEquals(0, model.emailResend.wait.seconds)
    }

    @Test
    fun le_lien_de_confirmation_part_tout_seul() = runTest {
        val server = FakeServer { error(HttpStatusCode.Gone, "TOKEN_INVALID") }
        val model = VerifyEmailModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        await { !model.sending }
        assertEquals(ErrorCode.TOKEN_INVALID, model.refusal)
    }

    @Test
    fun le_lien_porte_le_mot_de_passe_garde_depuis_l_inscription() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.Accepted) }
        val session = AccountSession(server.client)
        val signup = SignupModel(session, invitation = null)
        signup.password.state.setTextAndPlaceCursorAtEnd("douze caracteres")
        signup.signup("Camille", "camille@example.test", "fr", healthConsent = true, termsAccepted = true)
        await { !signup.sending }

        VerifyEmailModel(session, SerelinaApi(server.client), "jeton")
        await { server.requests.size == 2 }
        assertTrue("\"password\":\"douze caracteres\"" in (server.requests.last().body as TextContent).text)
    }

    @Test
    fun sans_mot_de_passe_garde_l_ecran_du_lien_le_demande() = runTest {
        val server = FakeServer { error(HttpStatusCode.BadRequest, "VALIDATION_FAILED", "password") }
        val model = VerifyEmailModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        await { !model.sending }
        assertTrue(model.asksPassword)
        assertFalse(model.typed)

        server.answer = { error(HttpStatusCode.Unauthorized, "INVALID_CREDENTIALS") }
        model.password.setTextAndPlaceCursorAtEnd("autre mot de passe")
        model.verifyWithPassword()
        await { !model.sending }
        assertTrue(model.asksPassword && model.typed)
        assertTrue("autre mot de passe" in (server.requests.last().body as TextContent).text)
    }

    @Test
    fun un_lien_de_mot_de_passe_refuse_a_l_ouverture_est_expire() = runTest {
        val server = FakeServer { error(HttpStatusCode.Gone, "TOKEN_INVALID") }
        val model = NewPasswordModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        await { model.link != null }
        assertTrue(model.expired)
    }

    @Test
    fun un_lien_qui_expire_avant_l_envoi_aussi() = runTest {
        val server = FakeServer { json("""{"email":"camille@example.test"}""") }
        val model = NewPasswordModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        await { model.link != null }
        assertFalse(model.expired)

        server.answer = { error(HttpStatusCode.Gone, "TOKEN_INVALID") }
        model.password.state.setTextAndPlaceCursorAtEnd("douze caracteres")
        model.save()
        await { !model.sending }
        assertTrue(model.expired)
    }
}
