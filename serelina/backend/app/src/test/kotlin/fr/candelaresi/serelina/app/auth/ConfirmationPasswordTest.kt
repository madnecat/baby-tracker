package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.PasswordResetConfirmRequest
import fr.candelaresi.serelina.contract.PasswordResetRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals

/** Le lien de confirmation ne suffit pas : il faut aussi le mot de passe choisi à l'inscription (P-16). */
class ConfirmationPasswordTest {
    @Test
    fun `le lien sans le bon mot de passe ne confirme rien, et le mot de passe oublie rend l'adresse a sa proprietaire`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val stranger = authClient()
            val owner = authClient()
            val email = uniqueEmail()
            stranger.signup(signupRequest(email, password = STRANGER_PASSWORD))
            mailbox.awaitEmail(email)
            val link = mailbox.lastTokenFor(email)

            val opened = owner.verify(link, password = "")
            assertEquals(400, opened.status.value)
            assertEquals("password", opened.body<ApiError>().field)
            assertEquals(ErrorCode.INVALID_CREDENTIALS, owner.verify(link, PASSWORD).errorCode())
            assertEquals(ErrorCode.EMAIL_NOT_VERIFIED, stranger.login(email, STRANGER_PASSWORD).errorCode())

            owner.post(ApiPaths.AUTH_PASSWORD_RESET) { setBody(PasswordResetRequest(email)) }
            mailbox.awaitEmail(email, n = 2)
            val reset = PasswordResetConfirmRequest(mailbox.lastTokenFor(email), PASSWORD, "Europe/Paris")
            assertEquals(200, owner.post(ApiPaths.AUTH_PASSWORD_RESET_CONFIRM) { setBody(reset) }.status.value)
            assertEquals(ErrorCode.INVALID_CREDENTIALS, stranger.login(email, STRANGER_PASSWORD).errorCode())
        }
    }

    @Test
    fun `un mot de passe absent ou faux n'utilise pas le lien`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val email = uniqueEmail()
            client.signup(signupRequest(email))
            mailbox.awaitEmail(email)
            val link = mailbox.lastTokenFor(email)
            client.verify(link, password = "")
            client.verify(link, STRANGER_PASSWORD)
            assertEquals(200, client.verify(link, PASSWORD).status.value)
        }
    }

    @Test
    fun `un mot de passe faux compte comme une connexion ratee, un lien inconnu non`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox, clock = TestClock())) {
            val client = authClient()
            val email = uniqueEmail()
            client.signup(signupRequest(email))
            mailbox.awaitEmail(email)
            val link = mailbox.lastTokenFor(email)
            repeat(12) { assertEquals(ErrorCode.TOKEN_INVALID, client.verify("A".repeat(43), PASSWORD).errorCode()) }
            repeat(10) { assertEquals(ErrorCode.INVALID_CREDENTIALS, client.verify(link, STRANGER_PASSWORD).errorCode()) }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, client.verify(link, PASSWORD).errorCode())
        }
    }

    private suspend fun HttpClient.verify(token: String, password: String): HttpResponse =
        post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(token, "Europe/Paris", password)) }

    private suspend fun HttpClient.login(email: String, password: String): HttpResponse =
        post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, password)) }

    private companion object {
        const val STRANGER_PASSWORD = "choisi-par-un-autre"
    }
}
