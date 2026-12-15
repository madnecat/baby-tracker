package fr.candelaresi.serelina.app.auth

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Argon2id aux réglages de la prod, bcrypt de la 0.20, hachages abîmés (B-103 ; tests.md « Mots de passe »). */
class PasswordHasherTest {
    private val hasher = PasswordHasher()

    @Test
    fun `Argon2id aux reglages de la prod, avec un sel different a chaque fois`() {
        val a = hasher.hash("douze-caracteres")
        val b = hasher.hash("douze-caracteres")
        assertTrue(a.startsWith("\$argon2id\$v=19\$m=19456,t=2,p=1\$"))
        assertNotEquals(a, b)
        assertTrue(hasher.verify("douze-caracteres", a))
        assertFalse(hasher.verify("douze-caracteres!", a))
        assertFalse(hasher.needsRehash(a))
    }

    @Test
    fun `un hachage d'une autre bibliotheque (argon2-cffi) est reconnu`() {
        // Le hachage du compte de démo a été calculé avec la bibliothèque de référence, pas avec ce code.
        assertTrue(hasher.verify(fr.candelaresi.serelina.persistence.testing.DEMO_PASSWORD, fr.candelaresi.serelina.persistence.testing.DEMO_PASSWORD_HASH))
    }

    @Test
    fun `bcrypt de la 0_20 accepte, puis a refaire`() {
        // Vecteur de test d'OpenBSD : « U*U », coût 5.
        val bcrypt = "\$2a\$05\$CCCCCCCCCCCCCCCCCCCCC.E5YPO9kmyuRGyh0XouQYb4YMJKvyOeW"
        assertTrue(hasher.verify("U*U", bcrypt))
        assertFalse(hasher.verify("U*V", bcrypt))
        assertTrue(hasher.needsRehash(bcrypt))
        // Des réglages Argon2id différents sont refaits aussi.
        assertTrue(hasher.needsRehash(PasswordHasher(memoryKib = 64, iterations = 1).hash("douze-caracteres")))
    }

    @Test
    fun `un hachage abime, inconnu ou absent ne laisse jamais entrer`() {
        for (bad in listOf("", "\$argon2id\$fictif", "\$argon2id\$v=19\$m=999999999,t=2,p=1\$AAAA\$AAAA", "\$1\$md5", "texte en clair")) {
            assertFalse(hasher.verify("texte en clair", bad), bad)
        }
        assertFalse(hasher.verify("n'importe quoi", null))
    }
}
