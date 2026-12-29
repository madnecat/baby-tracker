package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.app.LogCapture
import fr.candelaresi.serelina.app.TEST_DATABASE
import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.account.meStatus
import fr.candelaresi.serelina.app.auth.PASSWORD
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.signup
import fr.candelaresi.serelina.app.auth.signupRequest
import fr.candelaresi.serelina.app.auth.uniqueEmail
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.household
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.inspect
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.me
import fr.candelaresi.serelina.app.household.newInvitation
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.household.token
import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.AdminAccountHousehold
import fr.candelaresi.serelina.contract.AdminAccountResponse
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import fr.candelaresi.serelina.domain.AccountId
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Les comptes vus par l'administration (B-114, H10.19) : retrouver, bloquer, débloquer, supprimer, journal. */
class AdminAccountsTest {
    @Test
    fun `retrouver un compte par son adresse exacte, sans prenom`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            val basile = client.someone(mailbox, "Basile")
            val email = client.me(basile).email

            val response = client.adminSearch(admin, email.uppercase())
            assertEquals(200, response.status.value)
            assertFalse(response.bodyAsText().contains("Basile", ignoreCase = true), "ni prénom ni adresse")
            val found = response.body<AdminAccountResponse>()
            assertEquals(basile.accountId, found.id)
            assertEquals(AdminAccountHousehold(basile.householdId, "parent", lastParent = true), found.household)
            assertEquals("active", found.status)
            assertEquals("2026-03-29T01:30:00Z", found.createdAt)
            assertEquals("2026-03-29T01:30:00Z", found.lastUsedAt)
            assertFalse(found.isAdmin)

            assertEquals(ErrorCode.NOT_FOUND, client.adminSearch(admin, email.drop(1)).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.adminSearch(admin, "basile").errorCode())

            val pending = uniqueEmail()
            client.signup(signupRequest(pending))
            val unverified = client.adminSearch(admin, pending).body<AdminAccountResponse>()
            assertEquals("unverified", unverified.status)
            assertNull(unverified.household)
            assertNull(unverified.lastUsedAt)
        }
    }

    @Test
    fun `bloquer ferme les sessions et annule les invitations, debloquer rend la connexion`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            val alix = client.someone(mailbox, "Alix")
            val email = client.me(alix).email
            val invitation = client.newInvitation(alix, "caregiver")

            LogCapture().use { logs ->
                assertEquals(204, client.adminBlock(admin, alix.accountId).status.value)
                val line = logs.lines().single { "admin.account.blocked" in it }
                assertTrue(""""accountId":"${admin.accountId}"""" in line && """"targetAccountId":"${alix.accountId}"""" in line, line)
                assertTrue(""""reason":"abus"""" in line, line)
            }
            assertEquals(401, client.meStatus(alix))
            assertEquals(ErrorCode.INVITATION_INVALID, client.inspect(invitation.token).errorCode())
            val login = LoginRequest(email, PASSWORD)
            assertEquals(ErrorCode.ACCOUNT_BLOCKED, client.post(ApiPaths.AUTH_LOGIN) { setBody(login) }.errorCode())
            assertEquals("blocked", client.adminSearch(admin, email).body<AdminAccountResponse>().status)
            // Déjà bloqué : même réponse, rien de plus au journal.
            assertEquals(204, client.adminBlock(admin, alix.accountId).status.value)

            clock.advance(Duration.ofMinutes(1))
            assertEquals(204, client.adminUnblock(admin, alix.accountId).status.value)
            assertEquals(204, client.adminUnblock(admin, alix.accountId).status.value)
            assertEquals(200, client.post(ApiPaths.AUTH_LOGIN) { setBody(login) }.status.value)
            assertEquals(listOf("unblock" to null, "block" to "abus"), client.actionsOn(admin, alix.accountId).map { it.action to it.reason })
        }
    }

    @Test
    fun `supprimer suit les memes regles que supprimer son compte`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            val alix = client.someone(mailbox, "Alix")
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            val nanny = client.join(alix, client.someone(mailbox, "Gaby"), "caregiver")
            suspend fun lastParent(who: Someone) = client.adminSearch(admin, client.me(who).email).body<AdminAccountResponse>().household?.lastParent
            assertEquals(listOf(false, false), listOf(alix, nanny).map { lastParent(it) })

            assertEquals(204, client.adminDelete(admin, camille.accountId).status.value)
            assertEquals(401, client.meStatus(camille))
            assertEquals(setOf("Alix", "Gaby"), client.householdOf(alix).members.map { it.displayName }.toSet())

            assertEquals(true, lastParent(alix))
            // Le dernier parent : le foyer part, l'aidant en retrouve un vide.
            assertEquals(204, client.adminDelete(admin, alix.accountId, reason = "autre").status.value)
            assertNotEquals(alix.householdId, client.me(nanny).household?.id)
            // Le journal garde la ligne après le compte.
            assertEquals(listOf("delete" to "autre"), client.actionsOn(admin, alix.accountId).map { it.action to it.reason })
            assertEquals(ErrorCode.NOT_FOUND, client.adminDelete(admin, alix.accountId).errorCode())
        }
    }

    @Test
    fun `un compte bloque avant d'etre confirme le reste - ni son lien ni une nouvelle inscription n'y changent rien`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            val email = uniqueEmail()
            client.signup(signupRequest(email))
            mailbox.awaitEmail(email)
            val link = mailbox.lastTokenFor(email)
            val id = client.adminSearch(admin, email).body<AdminAccountResponse>().id
            assertEquals(204, client.adminBlock(admin, id).status.value)
            assertEquals("blocked", client.adminSearch(admin, email).body<AdminAccountResponse>().status)
            assertEquals(ErrorCode.ACCOUNT_BLOCKED, client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(link, "Europe/Paris", PASSWORD)) }.errorCode())

            // Le lien a expiré : le compte n'est pas effacé, et l'inscription ne renvoie pas d'e-mail.
            clock.advance(Duration.ofHours(25))
            assertEquals(202, client.signup(signupRequest(email)).status.value)
            val again = client.adminSearch(admin, email).body<AdminAccountResponse>()
            assertEquals(id to "blocked", again.id to again.status)
        }
    }

    @Test
    fun `une requete deja authentifiee ne passe plus une fois le compte bloque`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            val alix = client.someone(mailbox, "Alix")
            assertEquals(204, client.adminBlock(admin, alix.accountId).status.value)
            val access = HouseholdAccess(TEST_DATABASE)
            val refused = assertFailsWith<ApiException> {
                access.inParentHousehold(AccountId(UUID.fromString(alix.accountId)), alix.householdId) { error("jamais exécuté") }
            }
            assertEquals(ErrorCode.UNAUTHENTICATED, refused.code)
        }
    }

    @Test
    fun `mot de passe faux, motif inconnu, compte inconnu ou administrateur - rien ne change`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            val alix = client.someone(mailbox, "Alix")

            assertEquals(ErrorCode.VALIDATION_FAILED, client.adminBlock(admin, alix.accountId, reason = "spam").errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.adminDelete(admin, alix.accountId, password = "").errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.adminBlock(admin, UUID.randomUUID().toString()).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.adminUnblock(admin, "alix").errorCode())
            assertEquals(ErrorCode.ADMIN_ACCOUNT_PROTECTED, client.adminBlock(admin, admin.accountId).errorCode())
            assertEquals(ErrorCode.ADMIN_ACCOUNT_PROTECTED, client.adminDelete(admin, admin.accountId).errorCode())
            assertEquals(ErrorCode.ADMIN_PASSWORD_WRONG, client.adminBlock(admin, alix.accountId, password = "faux").errorCode())
            assertEquals(ErrorCode.ADMIN_PASSWORD_WRONG, client.adminUnblock(admin, alix.accountId, password = "faux").errorCode())
            repeat(3) { assertEquals(ErrorCode.ADMIN_PASSWORD_WRONG, client.adminDelete(admin, alix.accountId, password = "faux").errorCode()) }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, client.adminDelete(admin, alix.accountId).errorCode())
            assertEquals(200, client.meStatus(alix))
            assertEquals(200, client.household(alix).status.value)
            assertTrue(client.actionsOn(admin, alix.accountId).isEmpty())
        }
    }
}
