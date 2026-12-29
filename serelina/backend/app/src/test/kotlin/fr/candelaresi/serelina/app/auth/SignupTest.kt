package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.mail.EmailTemplate
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.ResendVerificationRequest
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Inscription et confirmation de l'adresse (B-103 ; api.md, tests.md « Comptes »). */
class SignupTest {
    @Test
    fun `inscription, lien, session web par cookie, et le foyer cree avec le fuseau envoye`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val email = uniqueEmail()
            val verified = client.signupAndVerify(mailbox, email, timezone = "America/Montreal")

            assertEquals(EmailTemplate.VERIFY, mailbox.awaitEmail(email).template)
            // Le web ne reçoit jamais le jeton dans le corps (tests.md, « Cookie et jeton »).
            val body = verified.body<SessionResponse>()
            assertNull(body.token)
            assertNull(Regex("\"token\"").find(verified.bodyAsText()))
            val setCookie = verified.headers.getAll(HttpHeaders.SetCookie)!!.single()
            assertTrue(setCookie.startsWith("${ApiHeaders.SESSION_COOKIE}="))
            for (attribute in listOf("HttpOnly", "Secure", "SameSite=Lax", "Path=/")) assertTrue(attribute in setCookie, attribute)
            assertTrue("Domain" !in setCookie)

            val me = client.get(ApiPaths.ME) { withCookie(verified.sessionCookie()) }.body<MeResponse>()
            assertEquals(email, me.email)
            assertEquals("Alix", me.displayName)
            assertEquals("fr", me.language)
            assertNotNull(me.healthConsentAt)
            assertEquals(false, me.isAdmin)
            val household = assertNotNull(me.household)
            assertEquals("America/Montreal", household.timezone)
            assertEquals("parent", household.role)
            // La fiche adulte du parent, et aucun enfant encore.
            assertEquals(listOf("adult" to "Alix"), household.persons.map { it.kind to it.displayName })
        }
    }

    @Test
    fun `une app recoit le jeton dans le corps, et pas de cookie`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val verified = client.signupAndVerify(mailbox, uniqueEmail(), app = true)
            assertNull(verified.headers[HttpHeaders.SetCookie])
            val token = verified.appToken()
            assertEquals(200, client.get(ApiPaths.ME) { withBearer(token) }.status.value)
        }
    }

    @Test
    fun `seul le hachage du jeton de session est en base`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val token = authClient().signupAndVerify(mailbox, uniqueEmail(), app = true).appToken()
            TestPostgres.connect(TestPostgres.appSettings).use { conn ->
                conn.prepareStatement("SELECT count(*) FROM sessions WHERE token_hash = ?").use {
                    it.setString(1, token)
                    it.executeQuery().use { rs -> rs.next(); assertEquals(0, rs.getInt(1)) }
                }
            }
        }
    }

    @Test
    fun `la version des textes acceptes est gardee, et vide pour une app qui ne l'envoie pas`() {
        serelinaTest(testDeps()) {
            val client = authClient()
            val (recent, old) = uniqueEmail() to uniqueEmail()
            assertEquals(202, client.signup(signupRequest(recent)).status.value)
            assertEquals(202, client.signup(signupRequest(old).copy(consentVersion = null)).status.value)
            assertEquals(listOf(CONSENT_VERSION, null), listOf(recent, old).map(::consentVersionOf))
        }
    }

    private fun consentVersionOf(email: String): String? = TestPostgres.connect(TestPostgres.appSettings).use { conn ->
        conn.prepareStatement("SELECT consent_version FROM accounts WHERE email = ?").use {
            it.setString(1, email)
            it.executeQuery().use { rs -> check(rs.next()); rs.getString(1) }
        }
    }

    @Test
    fun `une adresse deja confirmee recoit vous avez deja un compte, et rien ne change`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val email = uniqueEmail()
            client.signupAndVerify(mailbox, email)
            clock.advance(Duration.ofMinutes(2))

            // Même réponse qu'une nouvelle adresse : 202, sans corps.
            val again = client.signup(signupRequest(email.uppercase(), password = "un-autre-mot-de-passe", displayName = "Intrus", language = "en"))
            assertEquals(202, again.status.value)
            assertEquals("", again.bodyAsText())
            val exists = mailbox.awaitEmail(email, n = 2)
            assertEquals(EmailTemplate.ACCOUNT_EXISTS, exists.template)
            // Le prénom et la langue du vrai compte, pas ceux de l'inconnu.
            assertTrue("Alix" in exists.text)
            assertTrue("Intrus" !in exists.text)

            // Le mot de passe n'a pas changé.
            assertEquals(200, client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, PASSWORD)) }.status.value)
            assertEquals(
                ErrorCode.INVALID_CREDENTIALS,
                client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, "un-autre-mot-de-passe")) }.errorCode(),
            )
        }
    }

    @Test
    fun `une nouvelle inscription d'une adresse non confirmee remplace le mot de passe et annule les anciens liens`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val email = uniqueEmail()
            client.signup(signupRequest(email))
            mailbox.awaitEmail(email)
            val oldToken = mailbox.lastTokenFor(email)

            clock.advance(Duration.ofMinutes(2)) // un e-mail de confirmation par minute et par adresse
            assertEquals(202, client.signup(signupRequest(email, password = "nouveau-mot-de-passe")).status.value)
            mailbox.awaitEmail(email, n = 2)
            val newToken = mailbox.lastTokenFor(email)

            val old = client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(oldToken, "Europe/Paris", PASSWORD)) }
            assertEquals(ErrorCode.TOKEN_INVALID, old.errorCode())
            assertEquals(410, old.status.value)
            assertEquals(200, client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(newToken, "Europe/Paris", "nouveau-mot-de-passe")) }.status.value)
            assertEquals(200, client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, "nouveau-mot-de-passe")) }.status.value)
        }
    }

    @Test
    fun `un lien ne sert qu'une fois, et expire apres 24 heures`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val first = uniqueEmail()
            client.signup(signupRequest(first))
            mailbox.awaitEmail(first)
            val token = mailbox.lastTokenFor(first)
            assertEquals(200, client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(token, "Europe/Paris", PASSWORD)) }.status.value)
            assertEquals(
                ErrorCode.TOKEN_INVALID,
                client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(token, "Europe/Paris", PASSWORD)) }.errorCode(),
            )

            val late = uniqueEmail()
            client.signup(signupRequest(late))
            mailbox.awaitEmail(late)
            clock.advance(Duration.ofHours(24).plusSeconds(1))
            assertEquals(
                ErrorCode.TOKEN_INVALID,
                client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(mailbox.lastTokenFor(late), "Europe/Paris", PASSWORD)) }.errorCode(),
            )
            // Un jeton mal formé ne va pas jusqu'à la base.
            assertEquals(
                ErrorCode.TOKEN_INVALID,
                client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest("court", "Europe/Paris", PASSWORD)) }.errorCode(),
            )
        }
    }

    @Test
    fun `le fuseau du lien doit etre une region IANA`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val email = uniqueEmail()
            client.signup(signupRequest(email))
            mailbox.awaitEmail(email)
            for (zone in listOf("", "+02:00", "CEST", "Europe/Nulle-Part", "Etc/GMT+2", "SystemV/EST5", "UTC")) {
                val response = client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(mailbox.lastTokenFor(email), zone, PASSWORD)) }
                assertEquals(ErrorCode.VALIDATION_FAILED, response.errorCode(), zone)
            }
            // Le lien n'a pas été consommé par les essais refusés.
            assertEquals(
                200,
                client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(mailbox.lastTokenFor(email), "Europe/London", PASSWORD)) }.status.value,
            )
        }
    }

    @Test
    fun `les champs de l'inscription sont verifies`() {
        serelinaTest(testDeps()) {
            val client = authClient()
            val ok = signupRequest(uniqueEmail())
            val cases = listOf(
                ok.copy(healthConsent = false) to ErrorCode.CONSENT_REQUIRED,
                ok.copy(termsAccepted = false) to ErrorCode.CONSENT_REQUIRED,
                ok.copy(password = "onze-caract") to ErrorCode.PASSWORD_TOO_SHORT,
                ok.copy(email = "élise@example.test") to ErrorCode.VALIDATION_FAILED,
                ok.copy(email = "pas-une-adresse") to ErrorCode.VALIDATION_FAILED,
                ok.copy(displayName = "  ") to ErrorCode.VALIDATION_FAILED,
                ok.copy(language = "de") to ErrorCode.VALIDATION_FAILED,
                ok.copy(consentVersion = "la dernière") to ErrorCode.VALIDATION_FAILED,
            )
            for ((request, code) in cases) assertEquals(code, client.signup(request).errorCode(), request.toString())
        }
    }

    @Test
    fun `renvoyer le lien, toujours 202, une fois par minute, et seul le dernier lien marche`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val email = uniqueEmail()
            client.signup(signupRequest(email))
            mailbox.awaitEmail(email)
            val first = mailbox.lastTokenFor(email)

            // Moins d'une minute après l'inscription : refusé, que le compte existe ou non.
            val tooSoon = client.post(ApiPaths.AUTH_VERIFY_EMAIL_RESEND) { setBody(ResendVerificationRequest(email)) }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, tooSoon.errorCode())
            assertEquals(429, tooSoon.status.value)

            clock.advance(Duration.ofSeconds(61))
            assertEquals(202, client.post(ApiPaths.AUTH_VERIFY_EMAIL_RESEND) { setBody(ResendVerificationRequest(email)) }.status.value)
            mailbox.awaitEmail(email, n = 2)
            val second = mailbox.lastTokenFor(email)
            assertNotEquals(first, second)
            // Une adresse inconnue : même réponse, aucun e-mail.
            val unknown = uniqueEmail("inconnu")
            assertEquals(202, client.post(ApiPaths.AUTH_VERIFY_EMAIL_RESEND) { setBody(ResendVerificationRequest(unknown)) }.status.value)

            assertEquals(ErrorCode.TOKEN_INVALID, client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(first, "Europe/Paris", PASSWORD)) }.errorCode())
            assertEquals(200, client.post(ApiPaths.AUTH_VERIFY_EMAIL) { setBody(VerifyEmailRequest(second, "Europe/Paris", PASSWORD)) }.status.value)
            assertTrue(mailbox.sent.none { it.to == unknown })
        }
    }

    @Test
    fun `un compte jamais confirme est supprime quand son lien a expire`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val abandoned = uniqueEmail("abandon")
            client.signup(signupRequest(abandoned))
            mailbox.awaitEmail(abandoned)
            clock.advance(Duration.ofHours(25))
            // Le prochain passage du serveur (une inscription, quelle qu'elle soit) fait le ménage.
            client.signup(signupRequest(uniqueEmail()))
            TestPostgres.connect(TestPostgres.appSettings).use { conn ->
                conn.prepareStatement("SELECT count(*) FROM accounts WHERE email = ?").use {
                    it.setString(1, abandoned)
                    it.executeQuery().use { rs -> rs.next(); assertEquals(0, rs.getInt(1)) }
                }
            }
        }
    }

    @Test
    fun `l'inscription exige l'en-tete X-Requested-With, comme toute requete qui modifie`() {
        serelinaTest(testDeps()) {
            val response = createClient { }.post("http://localhost:${fr.candelaresi.serelina.app.API_PORT}${ApiPaths.AUTH_SIGNUP}") {
                header(HttpHeaders.ContentType, "application/json")
                setBody("{}")
            }
            assertEquals(403, response.status.value)
        }
    }
}
