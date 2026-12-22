package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.admin.adminBlock
import fr.candelaresi.serelina.app.admin.adminUnblock
import fr.candelaresi.serelina.app.admin.administrator
import fr.candelaresi.serelina.app.mail.EmailTemplate
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.PasswordResetConfirmRequest
import fr.candelaresi.serelina.contract.PasswordResetInspectRequest
import fr.candelaresi.serelina.contract.PasswordResetInspectResponse
import fr.candelaresi.serelina.contract.PasswordResetRequest
import fr.candelaresi.serelina.contract.SessionResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Mot de passe oublié (B-104 ; api.md, tests.md « Liens à usage unique »). */
class PasswordResetTest {
    private val newPassword = "nouveau-mot-de-passe-fictif"

    private suspend fun HttpClient.askReset(email: String): HttpResponse =
        post(ApiPaths.AUTH_PASSWORD_RESET) { setBody(PasswordResetRequest(email)) }

    private suspend fun HttpClient.inspect(token: String): HttpResponse =
        post(ApiPaths.AUTH_PASSWORD_RESET_INSPECT) { setBody(PasswordResetInspectRequest(token)) }

    private suspend fun HttpClient.confirm(token: String, password: String = newPassword, timezone: String = "Europe/Paris"): HttpResponse =
        post(ApiPaths.AUTH_PASSWORD_RESET_CONFIRM) { setBody(PasswordResetConfirmRequest(token, password, timezone)) }

    @Test
    fun `lien, adresse affichee, nouveau mot de passe, session ouverte et autres appareils deconnectes`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val email = uniqueEmail()
            val otherDevice = client.signupAndVerify(mailbox, email).sessionCookie()

            assertEquals(202, client.askReset(email).status.value)
            assertEquals(EmailTemplate.RESET, mailbox.awaitEmail(email, n = 2).template)
            val token = mailbox.lastTokenFor(email)

            // inspect n'utilise pas le lien : on peut l'appeler deux fois.
            repeat(2) { assertEquals(email, client.inspect(token).body<PasswordResetInspectResponse>().email) }

            val confirmed = client.confirm(token)
            assertEquals(200, confirmed.status.value)
            assertEquals(email, client.get(ApiPaths.ME) { withCookie(confirmed.sessionCookie()) }.body<MeResponse>().email)
            assertEquals(401, client.get(ApiPaths.ME) { withCookie(otherDevice) }.status.value)

            // L'ancien mot de passe ne marche plus, le nouveau oui.
            assertEquals(ErrorCode.INVALID_CREDENTIALS, client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, PASSWORD)) }.errorCode())
            assertEquals(200, client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, newPassword)) }.status.value)

            // Usage unique.
            assertEquals(ErrorCode.TOKEN_INVALID, client.inspect(token).errorCode())
            assertEquals(ErrorCode.TOKEN_INVALID, client.confirm(token).errorCode())
        }
    }

    @Test
    fun `toujours 202, aucun e-mail pour une adresse inconnue, un e-mail par minute et par adresse`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val unknown = uniqueEmail("inconnu")
            assertEquals(202, client.askReset(unknown).status.value)
            assertTrue(mailbox.sent.none { it.to == unknown })

            val email = uniqueEmail()
            client.signupAndVerify(mailbox, email)
            assertEquals(202, client.askReset(email).status.value)
            mailbox.awaitEmail(email, n = 2)
            // Une deuxième demande dans la minute : même réponse, pas de deuxième e-mail.
            assertEquals(202, client.askReset(email).status.value)
            clock.advance(Duration.ofSeconds(61))
            assertEquals(202, client.askReset(email).status.value)
            mailbox.awaitEmail(email, n = 3)
            assertEquals(3, mailbox.sent.count { it.to == email })
            assertEquals(ErrorCode.VALIDATION_FAILED, client.askReset("pas-une-adresse").errorCode())
        }
    }

    @Test
    fun `seul le dernier lien marche, et il expire apres une heure`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val email = uniqueEmail()
            client.signupAndVerify(mailbox, email)
            client.askReset(email)
            mailbox.awaitEmail(email, n = 2)
            val first = mailbox.lastTokenFor(email)
            clock.advance(Duration.ofSeconds(61))
            client.askReset(email)
            mailbox.awaitEmail(email, n = 3)
            val second = mailbox.lastTokenFor(email)

            assertEquals(ErrorCode.TOKEN_INVALID, client.inspect(first).errorCode())
            clock.advance(Duration.ofHours(1))
            assertEquals(410, client.inspect(second).status.value)
            assertEquals(ErrorCode.TOKEN_INVALID, client.confirm(second).errorCode())
        }
    }

    @Test
    fun `le lien confirme une adresse pas encore confirmee et cree le foyer`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val email = uniqueEmail()
            client.signup(signupRequest(email))
            mailbox.awaitEmail(email)
            client.askReset(email)
            mailbox.awaitEmail(email, n = 2)

            val confirmed = client.confirm(mailbox.lastTokenFor(email), timezone = "America/Montreal")
            assertEquals(200, confirmed.status.value)
            val me = client.get(ApiPaths.ME) { withCookie(confirmed.sessionCookie()) }.body<MeResponse>()
            assertEquals("America/Montreal", assertNotNull(me.household).timezone)
        }
    }

    @Test
    fun `nouveau mot de passe et fuseau verifies avant d'utiliser le lien`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val email = uniqueEmail()
            client.signupAndVerify(mailbox, email)
            client.askReset(email)
            mailbox.awaitEmail(email, n = 2)
            val token = mailbox.lastTokenFor(email)

            assertEquals(ErrorCode.PASSWORD_TOO_SHORT, client.confirm(token, password = "court").errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.confirm(token, timezone = "Paris").errorCode())
            assertEquals(200, client.confirm(token).status.value)
        }
    }

    @Test
    fun `un compte bloque ne recoit pas de lien, et son ancien lien ne sert plus`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            val email = uniqueEmail()
            val id = client.signupAndVerify(mailbox, email).body<SessionResponse>().me.id
            client.askReset(email)
            mailbox.awaitEmail(email, n = 2)
            val token = mailbox.lastTokenFor(email)
            assertEquals(204, client.adminBlock(admin, id).status.value)

            assertEquals(ErrorCode.ACCOUNT_BLOCKED, client.inspect(token).errorCode())
            assertEquals(ErrorCode.ACCOUNT_BLOCKED, client.confirm(token).errorCode())
            // Une nouvelle demande répond pareil, mais rien ne part ; débloqué, le lien d'avant sert encore.
            clock.advance(Duration.ofSeconds(61))
            assertEquals(202, client.askReset(email).status.value)
            assertEquals(204, client.adminUnblock(admin, id).status.value)
            assertEquals(200, client.confirm(token).status.value)
        }
    }

    @Test
    fun `trop de liens faux depuis la meme adresse IP`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            repeat(20) { assertEquals(ErrorCode.TOKEN_INVALID, client.inspect("faux-jeton-$it-aaaaaaaaaaaaaaaa").errorCode()) }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, client.inspect("faux-jeton-encore-aaaaaaaaaaaaaaaa").errorCode())
        }
}
