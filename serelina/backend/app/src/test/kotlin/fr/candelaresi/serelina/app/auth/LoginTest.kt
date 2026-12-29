package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.TEST_HASHER
import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.bouncycastle.crypto.generators.OpenBSDBCrypt
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Connexion, limitation des tentatives, blocage, hachages de la 0.20 (B-103 ; tests.md). */
class LoginTest {
    private fun login(email: String, password: String = PASSWORD) = LoginRequest(email, password)

    /** Un compte confirmé avec le mot de passe de test, créé directement en base. */
    private fun confirmedAccount(email: String, hash: String = TEST_HASHER.hash(PASSWORD)): UUID =
        TestData().use { it.unCompte(email = email, motDePasseHachage = hash) }.value

    @Test
    fun `connexion, mauvais mot de passe et adresse inconnue donnent la meme erreur`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            val email = uniqueEmail()
            confirmedAccount(email)

            val wrong = client.post(ApiPaths.AUTH_LOGIN) { setBody(login(email, "mauvais-mot-de-passe")) }
            val unknown = client.post(ApiPaths.AUTH_LOGIN) { setBody(login(uniqueEmail("inconnu"))) }
            assertEquals(401, wrong.status.value)
            assertEquals(ErrorCode.INVALID_CREDENTIALS, wrong.errorCode())
            assertEquals(ErrorCode.INVALID_CREDENTIALS, unknown.errorCode())

            // L'adresse se compare sans les majuscules.
            val ok = client.post(ApiPaths.AUTH_LOGIN) { setBody(login(email.uppercase())) }
            assertEquals(200, ok.status.value)
            assertEquals(email, client.get(ApiPaths.ME) { withCookie(ok.sessionCookie()) }.body<MeResponse>().email)
        }

    @Test
    fun `EMAIL_NOT_VERIFIED seulement apres un mot de passe correct`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val email = uniqueEmail()
            client.signup(signupRequest(email))
            assertEquals(ErrorCode.INVALID_CREDENTIALS, client.post(ApiPaths.AUTH_LOGIN) { setBody(login(email, "mauvais-mot-de-passe")) }.errorCode())
            val unverified = client.post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) }
            assertEquals(403, unverified.status.value)
            assertEquals(ErrorCode.EMAIL_NOT_VERIFIED, unverified.errorCode())
        }
    }

    @Test
    fun `ACCOUNT_BLOCKED seulement apres un mot de passe correct, et le blocage est reverifie a chaque requete`() =
        serelinaTest(testDeps()) {
            val client = authClient()
            val email = uniqueEmail()
            val id = confirmedAccount(email)
            val token = client.post(ApiPaths.AUTH_LOGIN) {
                header(ApiHeaders.CLIENT, ApiHeaders.CLIENT_IOS)
                setBody(login(email))
            }.appToken()

            block(id)
            // La session ouverte avant le blocage ne marche plus, et toutes ses sessions sont fermées.
            assertEquals(ErrorCode.ACCOUNT_BLOCKED, client.get(ApiPaths.ME) { withBearer(token) }.errorCode())
            assertEquals(0, sessionsOf(id))
            assertEquals(ErrorCode.UNAUTHENTICATED, client.get(ApiPaths.ME) { withBearer(token) }.errorCode())

            assertEquals(ErrorCode.INVALID_CREDENTIALS, client.post(ApiPaths.AUTH_LOGIN) { setBody(login(email, "mauvais-mot-de-passe")) }.errorCode())
            assertEquals(ErrorCode.ACCOUNT_BLOCKED, client.post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) }.errorCode())
        }

    @Test
    fun `10 mots de passe faux par adresse IP, puis TOO_MANY_ATTEMPTS, meme avec le bon`() {
        val clock = TestClock()
        serelinaTest(testDeps(clock = clock)) {
            val email = uniqueEmail()
            confirmedAccount(email)
            val attacker = authClient()
            val parent = authClient()

            repeat(10) {
                assertEquals(ErrorCode.INVALID_CREDENTIALS, attacker.post(ApiPaths.AUTH_LOGIN) { setBody(login(email, "essai-numero-$it")) }.errorCode())
            }
            val blocked = attacker.post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) }
            assertEquals(429, blocked.status.value)
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, blocked.errorCode())

            // Pas de blocage par compte : le parent, depuis une autre adresse, se connecte.
            assertEquals(200, parent.post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) }.status.value)

            // 15 minutes plus tard, l'adresse IP peut réessayer.
            clock.advance(Duration.ofMinutes(15).plusSeconds(1))
            assertEquals(200, attacker.post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) }.status.value)
        }
    }

    @Test
    fun `une connexion reussie ne compte pas comme une tentative`() =
        serelinaTest(testDeps()) {
            val email = uniqueEmail()
            confirmedAccount(email)
            val client = authClient()
            repeat(12) { assertEquals(200, client.post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) }.status.value) }
        }

    @Test
    fun `les compteurs ne gardent qu'un HMAC, et sont purges apres 24 heures`() {
        val clock = TestClock()
        serelinaTest(testDeps(clock = clock)) {
            val ip = "203.0.113.77"
            val client = authClient(ip = ip)
            client.post(ApiPaths.AUTH_LOGIN) { setBody(login(uniqueEmail(), "mauvais-mot-de-passe")) }
            TestPostgres.connect(TestPostgres.appSettings).use { conn ->
                conn.createStatement().use { st ->
                    st.executeQuery("SELECT key FROM login_attempts").use { rs ->
                        while (rs.next()) assertTrue(ip !in rs.getString(1) && rs.getString(1).matches(Regex("[0-9a-f]{64}")))
                    }
                }
            }
            clock.advance(Duration.ofHours(24).plusSeconds(1))
            client.post(ApiPaths.AUTH_LOGIN) { setBody(login(uniqueEmail(), "mauvais-mot-de-passe")) }
            TestPostgres.connect(TestPostgres.appSettings).use { conn ->
                conn.prepareStatement("SELECT count(*) FROM login_attempts WHERE attempted_at < ?").use {
                    it.setTimestamp(1, java.sql.Timestamp.from(clock.now.minus(Duration.ofHours(24))))
                    it.executeQuery().use { rs -> rs.next(); assertEquals(0, rs.getInt(1)) }
                }
            }
        }
    }

    @Test
    fun `l'en-tete CF-Connecting-IP n'est cru que depuis un relais de confiance`() =
        serelinaTest(testDeps(trustedProxies = listOf("10.99."))) {
            // La requête du test vient de la boucle locale, qui n'est plus de confiance : toutes les
            // adresses annoncées comptent ensemble, sous l'adresse réelle.
            val email = uniqueEmail()
            confirmedAccount(email)
            repeat(10) { n ->
                authClient(ip = "192.0.2.$n").post(ApiPaths.AUTH_LOGIN) { setBody(login(email, "mauvais-mot-de-passe")) }
            }
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, authClient(ip = "192.0.2.200").post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) }.errorCode())
            // Ménage : l'adresse réelle des tests ne doit pas rester bloquée pour les autres tests.
            TestPostgres.connect(TestPostgres.appSettings).use { conn -> conn.createStatement().use { it.execute("DELETE FROM login_attempts") } }
        }

    @Test
    fun `un hachage bcrypt de la 0_20 marche, puis est remplace par Argon2id`() =
        serelinaTest(testDeps()) {
            val email = uniqueEmail("repris")
            val bcrypt = OpenBSDBCrypt.generate("2b", PASSWORD.toCharArray(), ByteArray(16) { it.toByte() }, 10)
            val id = confirmedAccount(email, hash = bcrypt)

            assertEquals(200, authClient().post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) }.status.value)
            val stored = assertNotNull(passwordHashOf(id))
            assertTrue(stored.startsWith("\$argon2id\$"), "converti")
            assertEquals(200, authClient().post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) }.status.value)
        }

    @Test
    fun `un mot de passe change pendant la connexion n'ouvre rien avec l'ancien, et l'ancien ne revient pas`() =
        serelinaTest(testDeps()) {
            val old = mapOf(
                "a rehacher" to OpenBSDBCrypt.generate("2b", PASSWORD.toCharArray(), ByteArray(16) { it.toByte() }, 4),
                "a jour" to TEST_HASHER.hash(PASSWORD),
            )
            for ((case, hash) in old) {
                val email = uniqueEmail()
                val id = confirmedAccount(email, hash)
                val changed = TEST_HASHER.hash("$PASSWORD-2")
                val answer = TestPostgres.connect(TestPostgres.appSettings).use { conn ->
                    // Le changement est écrit mais pas validé : la connexion lit encore l'ancien, puis attend.
                    conn.autoCommit = false
                    conn.prepareStatement("UPDATE accounts SET password_hash = ? WHERE id = ?").use {
                        it.setString(1, changed)
                        it.setObject(2, id)
                        it.executeUpdate()
                    }
                    coroutineScope {
                        val attempt = async(Dispatchers.IO) { authClient().post(ApiPaths.AUTH_LOGIN) { setBody(login(email)) } }
                        withContext(Dispatchers.IO) { Thread.sleep(1_000) }
                        assertTrue(attempt.isActive, "$case : la connexion attend le changement")
                        conn.commit()
                        attempt.await()
                    }
                }
                assertEquals(ErrorCode.INVALID_CREDENTIALS, answer.errorCode(), case)
                assertEquals(changed, passwordHashOf(id), case)
            }
        }

    @Test
    fun `le compte de demo se connecte avec son mot de passe connu`() {
        assertTrue(PasswordHasher().verify(fr.candelaresi.serelina.persistence.testing.DEMO_PASSWORD, fr.candelaresi.serelina.persistence.testing.DEMO_PASSWORD_HASH))
    }

    // Écrit directement en base : le blocage par l'administration elle-même est dans AdminAccountsTest (B-114).
    private fun block(id: UUID) {
        TestPostgres.connect(TestPostgres.ownerSettings).use { conn ->
            conn.prepareStatement("UPDATE accounts SET blocked_at = now() WHERE id = ?").use { it.setObject(1, id); it.executeUpdate() }
        }
    }

    private fun sessionsOf(id: UUID): Int = TestPostgres.connect(TestPostgres.appSettings).use { conn ->
        conn.prepareStatement("SELECT count(*) FROM sessions WHERE account_id = ?").use {
            it.setObject(1, id)
            it.executeQuery().use { rs -> rs.next(); rs.getInt(1) }
        }
    }

    private fun passwordHashOf(id: UUID): String? = TestPostgres.connect(TestPostgres.appSettings).use { conn ->
        conn.prepareStatement("SELECT password_hash FROM accounts WHERE id = ?").use {
            it.setObject(1, id)
            it.executeQuery().use { rs -> if (rs.next()) rs.getString(1) else null }
        }
    }
}
