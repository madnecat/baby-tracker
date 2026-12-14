package fr.candelaresi.serelina.app.mail

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Les jetons des liens envoyés par e-mail (docs/v1/tests.md, « Liens à usage unique »). */
class EmailTokenTest {
    @Test
    fun `un jeton fait 256 bits en base64url, et deux jetons different`() {
        val a = EmailToken.generate()
        val b = EmailToken.generate()
        assertEquals(43, a.length)
        assertTrue(EmailToken.isWellFormed(a), a)
        assertNotEquals(a, b)
    }

    @Test
    fun `seul le hachage SHA-256 va en base, toujours le meme pour un meme jeton`() {
        // Vecteur connu : SHA-256 de « abc ».
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", EmailToken.hash("abc"))
        val token = EmailToken.generate()
        assertEquals(EmailToken.hash(token), EmailToken.hash(token))
        assertEquals(64, EmailToken.hash(token).length)
    }

    @Test
    fun `un texte qui n'est pas un jeton est refuse`() {
        for (bad in listOf("", "court", "a".repeat(21), "avec des espaces et assez long", "a".repeat(129), "x".repeat(30) + "&a=b")) {
            assertFalse(EmailToken.isWellFormed(bad), bad)
        }
    }
}
