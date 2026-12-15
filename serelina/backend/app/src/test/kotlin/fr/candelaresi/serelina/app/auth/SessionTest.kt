package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.TEST_HASHER
import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ChangePasswordRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.persistence.testing.TestData
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Sessions, déconnexion, changement de mot de passe, vue de l'aidant (B-103 ; tests.md « Sessions »). */
class SessionTest {
    private fun account(email: String) = TestData().use { it.unCompte(email = email, motDePasseHachage = TEST_HASHER.hash(PASSWORD)) }

    /** Une session d'app (jeton `Bearer`). */
    private suspend fun HttpClient.appSession(email: String, password: String = PASSWORD): String =
        post(ApiPaths.AUTH_LOGIN) {
            header(ApiHeaders.CLIENT, ApiHeaders.CLIENT_ANDROID)
            setBody(LoginRequest(email, password))
        }.appToken()

    @Test
    fun `sans session, ou avec un jeton inconnu, UNAUTHENTICATED`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            for (request in listOf<io.ktor.client.request.HttpRequestBuilder.() -> Unit>(
                {},
                { withBearer("jeton-inconnu-mais-bien-forme-1234567890") },
                { header(HttpHeaders.Authorization, "Basic abc") },
                { withCookie("n'importe quoi") },
            )) {
                val response = client.get(ApiPaths.ME, request)
                assertEquals(401, response.status.value)
                assertEquals(ErrorCode.UNAUTHENTICATED, response.errorCode())
            }
        }

    @Test
    fun `Authorization est prioritaire sur le cookie`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            val email = uniqueEmail()
            account(email)
            val cookie = client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, PASSWORD)) }.sessionCookie()
            val response = client.get(ApiPaths.ME) {
                withCookie(cookie)
                withBearer("jeton-inconnu-mais-bien-forme-1234567890")
            }
            assertEquals(ErrorCode.UNAUTHENTICATED, response.errorCode())
        }

    @Test
    fun `deconnexion, la session est fermee et le cookie efface`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            val email = uniqueEmail()
            account(email)
            val cookie = client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, PASSWORD)) }.sessionCookie()
            val logout = client.post(ApiPaths.AUTH_LOGOUT) { withCookie(cookie) }
            assertEquals(204, logout.status.value)
            assertTrue(logout.headers[HttpHeaders.SetCookie]!!.contains("Max-Age=0"))
            assertEquals(ErrorCode.UNAUTHENTICATED, client.get(ApiPaths.ME) { withCookie(cookie) }.errorCode())
        }

    @Test
    fun `me deconnecter de mes autres appareils garde cette session seulement`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            val email = uniqueEmail()
            account(email)
            val phone = client.appSession(email)
            val tablet = client.appSession(email)
            val other = uniqueEmail("autre")
            account(other)
            val otherAccount = client.appSession(other)

            assertEquals(204, client.post(ApiPaths.AUTH_LOGOUT_OTHERS) { withBearer(phone) }.status.value)
            assertEquals(200, client.get(ApiPaths.ME) { withBearer(phone) }.status.value)
            assertEquals(ErrorCode.UNAUTHENTICATED, client.get(ApiPaths.ME) { withBearer(tablet) }.errorCode())
            // Les sessions des autres comptes ne bougent pas.
            assertEquals(200, client.get(ApiPaths.ME) { withBearer(otherAccount) }.status.value)
        }

    @Test
    fun `changer de mot de passe, l'actuel puis le nouveau, et les autres appareils sont deconnectes`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            val email = uniqueEmail()
            account(email)
            val phone = client.appSession(email)
            val tablet = client.appSession(email)

            val wrong = client.post(ApiPaths.ME_PASSWORD) {
                withBearer(phone)
                setBody(ChangePasswordRequest(currentPassword = "pas-le-bon-mot-de-passe", newPassword = "nouveau-mot-de-passe"))
            }
            assertEquals(ErrorCode.CURRENT_PASSWORD_WRONG, wrong.errorCode())
            val short = client.post(ApiPaths.ME_PASSWORD) {
                withBearer(phone)
                setBody(ChangePasswordRequest(currentPassword = PASSWORD, newPassword = "court"))
            }
            assertEquals(ErrorCode.PASSWORD_TOO_SHORT, short.errorCode())

            val ok = client.post(ApiPaths.ME_PASSWORD) {
                withBearer(phone)
                setBody(ChangePasswordRequest(currentPassword = PASSWORD, newPassword = "nouveau-mot-de-passe"))
            }
            assertEquals(204, ok.status.value)
            assertEquals(200, client.get(ApiPaths.ME) { withBearer(phone) }.status.value)
            assertEquals(ErrorCode.UNAUTHENTICATED, client.get(ApiPaths.ME) { withBearer(tablet) }.errorCode())
            assertEquals(ErrorCode.INVALID_CREDENTIALS, client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, PASSWORD)) }.errorCode())
            assertEquals(200, client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, "nouveau-mot-de-passe")) }.status.value)
        }

    @Test
    fun `5 mots de passe actuels faux par compte, puis TOO_MANY_ATTEMPTS`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            val email = uniqueEmail()
            account(email)
            val token = client.appSession(email)
            repeat(5) {
                val r = client.post(ApiPaths.ME_PASSWORD) {
                    withBearer(token)
                    setBody(ChangePasswordRequest(currentPassword = "essai-faux-numero-$it", newPassword = "nouveau-mot-de-passe"))
                }
                assertEquals(ErrorCode.CURRENT_PASSWORD_WRONG, r.errorCode())
            }
            val blocked = client.post(ApiPaths.ME_PASSWORD) {
                withBearer(token)
                setBody(ChangePasswordRequest(currentPassword = PASSWORD, newPassword = "nouveau-mot-de-passe"))
            }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, blocked.errorCode())
        }

    @Test
    fun `une session expire apres 90 jours sans usage, et dure tant qu'elle sert`() {
        val clock = TestClock()
        serelinaTest(testDeps(clock = clock)) {
            val client = authClient()
            val email = uniqueEmail()
            account(email)
            val used = client.appSession(email)
            val forgotten = client.appSession(email)

            // Utilisée tous les 60 jours pendant 6 mois : toujours valable.
            repeat(3) {
                clock.advance(Duration.ofDays(60))
                assertEquals(200, client.get(ApiPaths.ME) { withBearer(used) }.status.value)
            }
            assertEquals(ErrorCode.UNAUTHENTICATED, client.get(ApiPaths.ME) { withBearer(forgotten) }.errorCode())
        }
    }

    @Test
    fun `le cookie du web suit la session quand elle est prolongee`() {
        val clock = TestClock()
        serelinaTest(testDeps(clock = clock)) {
            val client = authClient()
            val email = uniqueEmail()
            account(email)
            val cookie = client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, PASSWORD)) }.sessionCookie()
            // Moins d'une heure après : pas d'écriture, pas de nouveau cookie.
            assertEquals(null, client.get(ApiPaths.ME) { withCookie(cookie) }.headers[HttpHeaders.SetCookie])
            clock.advance(Duration.ofDays(1))
            val refreshed = client.get(ApiPaths.ME) { withCookie(cookie) }
            assertEquals(cookie, refreshed.sessionCookie())
        }
    }

    @Test
    fun `un aidant ne voit que les enfants du foyer`() =
        serelinaTest(testDeps()) {
            val email = uniqueEmail("aidant")
            TestData().use { data ->
                val foyer = data.unFoyer()
                data.unEnfant(foyer, prenom = "Lou")
                data.unMembre(foyer, role = "caregiver", compte = data.unCompte(prenom = "Gaby", email = email, motDePasseHachage = TEST_HASHER.hash(PASSWORD)))
            }
            val client = authClient()
            val me = client.get(ApiPaths.ME) { withBearer(client.appSession(email)) }.body<MeResponse>()
            val household = assertNotNull(me.household)
            assertEquals("caregiver", household.role)
            assertEquals(listOf("child" to "Lou"), household.persons.map { it.kind to it.displayName })
        }

    @Test
    fun `un parent voit les enfants puis les fiches adultes`() =
        serelinaTest(testDeps()) {
            val email = uniqueEmail()
            TestData().use { data ->
                val foyer = data.unFoyer(parent = data.unCompte(prenom = "Sacha", email = email, motDePasseHachage = TEST_HASHER.hash(PASSWORD)))
                data.unEnfant(foyer, prenom = "Lou")
            }
            val client = authClient()
            val me = client.get(ApiPaths.ME) { withBearer(client.appSession(email)) }.body<MeResponse>()
            assertEquals(listOf("child" to "Lou", "adult" to "Sacha"), me.household!!.persons.map { it.kind to it.displayName })
        }
}
