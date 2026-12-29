package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.TEST_HASHER
import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.mail.EmailTemplate
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ChangePasswordRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.bouncycastle.crypto.generators.OpenBSDBCrypt
import java.sql.Connection
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Deux gestes en même temps sur le même compte (P-16). Le premier est écrit mais pas validé : le second lit encore
 * l'ancien état, puis attend. Il doit décider d'après ce que le premier a laissé.
 */
class ConcurrentPasswordTest {
    private val changed = TEST_HASHER.hash("$PASSWORD-2")

    @Test
    fun `un mot de passe change pendant la connexion n'ouvre rien avec l'ancien, et l'ancien ne revient pas`() =
        serelinaTest(testDeps()) {
            val old = mapOf(
                "a rehacher" to OpenBSDBCrypt.generate("2b", PASSWORD.toCharArray(), ByteArray(16) { it.toByte() }, 4),
                "a jour" to TEST_HASHER.hash(PASSWORD),
            )
            for ((case, hash) in old) {
                val email = uniqueEmail()
                TestData().use { it.unCompte(email = email, motDePasseHachage = hash) }
                val client = authClient()
                val answer = during("UPDATE accounts SET password_hash = ? WHERE email = ?", changed, email) {
                    client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, PASSWORD)) }
                }
                assertEquals(ErrorCode.INVALID_CREDENTIALS, answer.errorCode(), case)
                assertEquals(changed, passwordHashOf(email), case)
            }
        }

    @Test
    fun `un mot de passe oublie termine pendant un changement l'emporte`() = serelinaTest(testDeps()) {
        val email = uniqueEmail()
        TestData().use { it.unCompte(email = email, motDePasseHachage = TEST_HASHER.hash(PASSWORD)) }
        val client = authClient()
        val session = client.post(ApiPaths.AUTH_LOGIN) { setBody(LoginRequest(email, PASSWORD)) }.sessionCookie()
        val answer = during("UPDATE accounts SET password_hash = ? WHERE email = ?", changed, email) {
            client.post(ApiPaths.ME_PASSWORD) {
                withCookie(session)
                setBody(ChangePasswordRequest(currentPassword = PASSWORD, newPassword = "$PASSWORD-3"))
            }
        }
        assertEquals(ErrorCode.CURRENT_PASSWORD_WRONG, answer.errorCode())
        assertEquals(changed, passwordHashOf(email))
    }

    @Test
    fun `une inscription pendant la confirmation ne change pas le compte confirme`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val email = uniqueEmail()
            assertEquals(202, authClient().signup(signupRequest(email)).status.value)
            mailbox.awaitEmail(email)
            val chosen = passwordHashOf(email)
            // Un e-mail par minute et par adresse.
            clock.advance(Duration.ofMinutes(2))
            val client = authClient()
            val answer = during("UPDATE accounts SET email_verified_at = now() WHERE email = ?", email) {
                client.signup(signupRequest(email, password = "$PASSWORD-2"))
            }
            assertEquals(202, answer.status.value)
            assertEquals(EmailTemplate.ACCOUNT_EXISTS, mailbox.awaitEmail(email, n = 2).template)
            assertEquals(chosen, passwordHashOf(email))
        }
    }

    /** Écrit [sql] sans valider, lance [second], attend que la base le bloque derrière cette écriture, puis valide. */
    private suspend fun during(sql: String, vararg values: String, second: suspend () -> HttpResponse): HttpResponse =
        withContext(Dispatchers.IO) {
            TestPostgres.connect(TestPostgres.appSettings).use { conn ->
                conn.autoCommit = false
                conn.prepareStatement(sql).use {
                    values.forEachIndexed { i, value -> it.setString(i + 1, value) }
                    assertEquals(1, it.executeUpdate())
                }
                val answer = async { second() }
                withTimeout(10_000) { while (!conn.blocksAnother()) delay(20) }
                conn.commit()
                answer.await()
            }
        }

    private fun Connection.blocksAnother(): Boolean = createStatement().use { st ->
        st.executeQuery("SELECT EXISTS (SELECT 1 FROM pg_locks WHERE NOT granted AND pg_backend_pid() = ANY (pg_blocking_pids(pid)))")
            .use { it.next() && it.getBoolean(1) }
    }

    private fun passwordHashOf(email: String): String = TestPostgres.connect(TestPostgres.appSettings).use { conn ->
        conn.prepareStatement("SELECT password_hash FROM accounts WHERE email = ?").use {
            it.setString(1, email)
            it.executeQuery().use { rs -> rs.next(); rs.getString(1) }
        }
    }
}
