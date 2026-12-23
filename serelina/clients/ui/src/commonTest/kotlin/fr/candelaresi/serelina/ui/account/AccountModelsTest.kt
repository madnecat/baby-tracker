package fr.candelaresi.serelina.ui.account

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.yield

@OptIn(ExperimentalCoroutinesApi::class)
class AccountModelsTest {
    @BeforeTest
    fun avant() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun apres() = Dispatchers.resetMain()

    @Test
    fun un_mot_de_passe_trop_court_n_envoie_rien() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.Accepted) }
        val model = SignupModel(SerelinaApi(server.client), invitation = null)
        model.password.setTextAndPlaceCursorAtEnd("court")
        model.signup("Camille", "camille@example.test", "fr", healthConsent = true, termsAccepted = true)
        assertTrue(model.triedTooShort)
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun l_inscription_rend_l_adresse_sans_les_espaces() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.Accepted) }
        val model = SignupModel(SerelinaApi(server.client), invitation = "jeton")
        model.password.setTextAndPlaceCursorAtEnd("douze caracteres")
        model.signup("Camille", "  camille@example.test ", "fr", healthConsent = true, termsAccepted = true)
        while (model.sending) yield()
        assertEquals("camille@example.test", model.done)
    }

    @Test
    fun le_renvoi_attend_une_minute_puis_recommence_a_attendre() = runTest {
        val server = FakeServer { respond("", HttpStatusCode.Accepted) }
        val model = ConfirmEmailModel(SerelinaApi(server.client), "camille@example.test")
        model.resend()
        assertTrue(server.requests.isEmpty())

        advanceTimeBy(60_001)
        assertEquals(0, model.wait.seconds)
        model.resend()
        while (model.sending) yield()
        assertEquals(1, server.requests.size)
        assertTrue(model.resent)
        assertEquals(60, model.wait.seconds)
    }

    @Test
    fun un_renvoi_qui_echoue_se_retente_tout_de_suite() = runTest {
        val server = FakeServer { throw Error("hors ligne") }
        val model = ForgotPasswordModel(SerelinaApi(server.client))
        advanceTimeBy(60_001)
        model.request("camille@example.test")
        while (model.sending) yield()
        assertFalse(model.resent)
        assertEquals(0, model.wait.seconds)
    }

    @Test
    fun le_lien_de_confirmation_part_tout_seul() = runTest {
        val server = FakeServer { error(HttpStatusCode.Gone, "TOKEN_INVALID") }
        val model = VerifyEmailModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        while (model.sending) yield()
        assertEquals(ErrorCode.TOKEN_INVALID, model.refusal)
    }

    @Test
    fun un_lien_de_mot_de_passe_refuse_a_l_ouverture_est_expire() = runTest {
        val server = FakeServer { error(HttpStatusCode.Gone, "TOKEN_INVALID") }
        val model = NewPasswordModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        while (model.link == null) yield()
        assertTrue(model.expired)
    }

    @Test
    fun un_lien_qui_expire_avant_l_envoi_aussi() = runTest {
        val server = FakeServer { json("""{"email":"camille@example.test"}""") }
        val model = NewPasswordModel(AccountSession(server.client), SerelinaApi(server.client), "jeton")
        while (model.link == null) yield()
        assertFalse(model.expired)

        server.answer = { error(HttpStatusCode.Gone, "TOKEN_INVALID") }
        model.password.setTextAndPlaceCursorAtEnd("douze caracteres")
        model.save()
        while (model.sending) yield()
        assertTrue(model.expired)
    }
}
