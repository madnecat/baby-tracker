package fr.candelaresi.serelina.app.mail

import fr.candelaresi.serelina.app.LogCapture
import fr.candelaresi.serelina.domain.account.EmailAddress
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** L'envoi en arrière-plan, le lien et les logs `mail.*` (B-115, docs/v1/logs.md). */
class TransactionalEmailsTest {
    private fun email(text: String) = checkNotNull(EmailAddress.parse(text))

    private val origin = "https://serelina.example.test"

    /** Un jeton fictif de 32 caractères base64url (192 bits). */
    private val token = "Zm9vYmFyLWZpY3RpZi1qZXRvbi0xMjM0"

    @Test
    fun `le lien de confirmation porte le jeton apres le diese, et le test peut le relire`() = runBlocking {
        val mailbox = InMemoryEmailSender()
        val emails = TransactionalEmails(mailbox, origin)
        withTimeout(5_000) { emails.sendAddressVerification(email("alice@example.test"), "Alice", EmailLanguage.FR, token).join() }

        val email = mailbox.sent.single()
        assertEquals(EmailTemplate.VERIFY, email.template)
        assertEquals("alice@example.test", email.to)
        assertContains(email.text, "$origin/verify-email#token=$token")
        assertEquals(token, mailbox.lastTokenFor("alice@example.test"))
    }

    @Test
    fun `le lien du mot de passe oublie mene a sa propre page`() = runBlocking {
        val mailbox = InMemoryEmailSender()
        val emails = TransactionalEmails(mailbox, origin)
        withTimeout(5_000) { emails.sendPasswordReset(email("bruno@example.test"), "Bruno", EmailLanguage.EN, token).join() }
        assertContains(mailbox.sent.single().text, "$origin/reset-password#token=$token")
    }

    @Test
    fun `l'e-mail deja un compte mene a la page du mot de passe oublie`() = runBlocking {
        val mailbox = InMemoryEmailSender()
        val emails = TransactionalEmails(mailbox, origin)
        withTimeout(5_000) { emails.sendAccountExists(email("alice@example.test"), "Alice", EmailLanguage.FR).join() }
        val email = mailbox.sent.single()
        assertEquals(EmailTemplate.ACCOUNT_EXISTS, email.template)
        assertContains(email.text, "$origin/forgot-password")
    }

    @Test
    fun `un jeton trop court ou avec des caracteres inattendus est refuse`() {
        val emails = TransactionalEmails(InMemoryEmailSender(), origin)
        for (bad in listOf("court", "a".repeat(21), "jeton avec espaces et assez long", "x".repeat(30) + "&next=evil")) {
            assertFailsWith<IllegalArgumentException> { emails.sendPasswordReset(email("a@example.test"), "Alice", EmailLanguage.FR, bad) }
        }
    }

    @Test
    fun `un envoi reussi est logge sans l'adresse, le prenom ni le jeton`() = runBlocking {
        LogCapture().use { logs ->
            val emails = TransactionalEmails(InMemoryEmailSender(), origin)
            withTimeout(5_000) { emails.sendAddressVerification(email("alice@example.test"), "Alice", EmailLanguage.FR, token).join() }
            val line = logs.lines().single { it.contains("\"mail.sent\"") }
            assertContains(line, "\"template\":\"verify\"")
            assertContains(line, "\"language\":\"fr\"")
            assertSafe(line)
        }
    }

    @Test
    fun `un envoi rate est logge en ERROR, sans le message du serveur, et ne casse rien`() = runBlocking {
        LogCapture().use { logs ->
            val mailbox = InMemoryEmailSender().apply {
                failure = IOException("550 mailbox alice@example.test unavailable")
            }
            val emails = TransactionalEmails(mailbox, origin)
            withTimeout(5_000) { emails.sendPasswordReset(email("alice@example.test"), "Alice", EmailLanguage.EN, token).join() }
            val line = logs.lines().single { it.contains("\"mail.failed\"") }
            assertContains(line, "\"level\":\"ERROR\"")
            assertContains(line, "\"template\":\"reset\"")
            assertContains(line, "java.io.IOException")
            assertSafe(line)

            // Le serveur revient : l'envoi suivant passe.
            mailbox.failure = null
            withTimeout(5_000) { emails.sendPasswordReset(email("alice@example.test"), "Alice", EmailLanguage.EN, token).join() }
            assertEquals(1, mailbox.sent.size)
        }
    }

    @Test
    fun `l'envoi ne bloque pas l'appelant, et close attend les envois en cours`() = runBlocking {
        val release = java.util.concurrent.CountDownLatch(1)
        val mailbox = InMemoryEmailSender()
        val slow = EmailSender { email -> release.await(); mailbox.send(email) }
        val emails = TransactionalEmails(slow, origin)

        val job = emails.sendAddressVerification(email("alice@example.test"), "Alice", EmailLanguage.FR, token)
        // La fonction est revenue alors que le serveur n'a pas encore répondu.
        assertFalse(job.isCompleted)
        release.countDown()
        withTimeout(5_000) { emails.close() }
        assertTrue(job.isCompleted)
        assertEquals(1, mailbox.sent.size)
    }

    @Test
    fun `a l'arret, un envoi bloque est logge puis abandonne apres le delai de grace`() = runBlocking {
        LogCapture().use { logs ->
            val never = java.util.concurrent.CountDownLatch(1)
            val blocked = EmailSender { never.await() } // un serveur qui ne répond jamais
            val emails = TransactionalEmails(blocked, origin)
            emails.sendAddressVerification(email("alice@example.test"), "Alice", EmailLanguage.FR, token)
            withTimeout(5_000) { emails.close(grace = kotlin.time.Duration.parse("200ms")) }
            val line = logs.lines().single { it.contains("\"mail.failed\"") }
            assertContains(line, "\"reason\":\"shutdown\"")
            assertContains(line, "\"template\":\"verify\"")
            assertSafe(line)
        }
    }

    @Test
    fun `au-dela de la file maximale, un nouvel e-mail est refuse et logge`() = runBlocking {
        LogCapture().use { logs ->
            val release = java.util.concurrent.CountDownLatch(1)
            val mailbox = InMemoryEmailSender()
            val slow = EmailSender { email -> release.await(); mailbox.send(email) }
            val emails = TransactionalEmails(slow, origin, maxPending = 3)
            val jobs = (1..4).map { emails.sendPasswordReset(email("alice@example.test"), "Alice", EmailLanguage.EN, token) }
            assertTrue(jobs.last().isCompleted)
            assertContains(logs.lines().single { it.contains("\"mail.failed\"") }, "\"reason\":\"queue_full\"")
            release.countDown()
            withTimeout(5_000) { emails.close() }
            assertEquals(3, mailbox.sent.size)
        }
    }

    private fun assertSafe(line: String) {
        assertFalse(line.contains("alice@example.test"), line)
        assertFalse(line.contains("Alice"), line)
        assertFalse(line.contains(token), line)
        // Pas « 550 » seul : l'heure du log peut finir par .550Z.
        assertFalse(line.contains("550 mailbox"), line)
        assertFalse(line.contains("unavailable"), line)
    }
}
