package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.PasswordResetConfirmRequest
import fr.candelaresi.serelina.contract.PasswordResetRequest
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.auth.PASSWORD
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.signup
import fr.candelaresi.serelina.app.auth.signupRequest
import fr.candelaresi.serelina.app.auth.uniqueEmail
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * L'invitation notée à l'inscription ne sert que si toutes les inscriptions faites avec cette adresse portent la
 * même. Sinon la personne reçoit son propre foyer, et accepte l'invitation une fois connectée.
 */
class SignupInvitationTest {
    @Test
    fun `deux inscriptions avec des invitations differentes donnent son propre foyer`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val bastien = client.someone(mailbox, "Bastien")
            val fromAlix = client.newInvitation(alix, "parent").token
            val fromBastien = client.newInvitation(bastien, "parent").token
            for ((first, second) in listOf(fromBastien to fromAlix, fromBastien to null, fromAlix to fromBastien, null to fromBastien)) {
                val email = uniqueEmail("sacha")
                client.signup(signupRequest(email, displayName = "Sacha").copy(invitationToken = first))
                mailbox.awaitEmail(email)
                clock.advance(Duration.ofMinutes(2)) // un e-mail de confirmation par minute et par adresse
                client.signup(signupRequest(email, displayName = "Sacha").copy(invitationToken = second))
                mailbox.awaitEmail(email, n = 2)
                val household = client.verify(mailbox.lastTokenFor(email))
                assertNotEquals(alix.householdId, household)
                assertNotEquals(bastien.householdId, household)
            }
            // Aucun des deux liens n'a servi : la personne accepte le bon une fois connectée.
            assertEquals(HttpStatusCode.OK, client.inspect(fromAlix).status)
            assertEquals(HttpStatusCode.OK, client.inspect(fromBastien).status)
        }
    }

    @Test
    fun `se reinscrire avec la meme invitation la garde`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val email = uniqueEmail("sacha")
            val request = signupRequest(email, displayName = "Sacha").copy(invitationToken = client.newInvitation(alix, "parent").token)
            client.signup(request)
            mailbox.awaitEmail(email)
            clock.advance(Duration.ofMinutes(2))
            client.signup(request)
            mailbox.awaitEmail(email, n = 2)
            assertEquals(alix.householdId, client.verify(mailbox.lastTokenFor(email)))
        }
    }

    @Test
    fun `le mot de passe oublie n'utilise pas l'invitation notee a l'inscription`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val bastien = client.someone(mailbox, "Bastien")
            val token = client.newInvitation(bastien, "parent").token
            val email = uniqueEmail("sacha")
            client.signup(signupRequest(email, displayName = "Sacha").copy(invitationToken = token))
            mailbox.awaitEmail(email)
            client.post(ApiPaths.AUTH_PASSWORD_RESET) { setBody(PasswordResetRequest(email)) }
            mailbox.awaitEmail(email, n = 2)
            val response = client.post(ApiPaths.AUTH_PASSWORD_RESET_CONFIRM) {
                header(ApiHeaders.CLIENT, ApiHeaders.CLIENT_ANDROID)
                setBody(PasswordResetConfirmRequest(token = mailbox.lastTokenFor(email), newPassword = "$PASSWORD-2", timezone = "Europe/Paris"))
            }
            assertEquals(200, response.status.value)
            assertNotEquals(bastien.householdId, response.body<SessionResponse>().me.household?.id)
            assertEquals(HttpStatusCode.OK, client.inspect(token).status)
        }
    }

    private suspend fun HttpClient.verify(token: String): String? {
        val response = post(ApiPaths.AUTH_VERIFY_EMAIL) {
            header(ApiHeaders.CLIENT, ApiHeaders.CLIENT_ANDROID)
            setBody(VerifyEmailRequest(token = token, timezone = "Europe/Paris", password = PASSWORD))
        }
        assertEquals(200, response.status.value)
        return response.body<SessionResponse>().me.household?.id
    }
}
