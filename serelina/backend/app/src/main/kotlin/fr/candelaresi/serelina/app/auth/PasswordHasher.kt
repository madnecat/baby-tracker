package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.domain.account.PasswordPolicy
import org.bouncycastle.crypto.generators.Argon2BytesGenerator
import org.bouncycastle.crypto.generators.OpenBSDBCrypt
import org.bouncycastle.crypto.params.Argon2Parameters
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.Semaphore

/**
 * Le hachage des mots de passe (docs/v1/base-de-donnees.md, « Mots de passe » ; tests.md).
 *
 * - **Argon2id** pour tout nouveau mot de passe, avec les réglages minimaux recommandés par l'OWASP
 *   (19 Mio de mémoire, 2 passes, 1 fil). Format standard « PHC » : `$argon2id$v=19$m=…,t=…,p=…$sel$hachage`.
 * - **bcrypt** (`$2a$`, `$2b$`, `$2y$`) : les hachages repris de la 0.20 sont acceptés, puis remplacés
 *   par un hachage Argon2id à la connexion suivante ([needsRehash]).
 *
 * Bouncy Castle, en Java pur : pas de bibliothèque native à installer dans l'image.
 */
class PasswordHasher(
    private val memoryKib: Int = 19 * 1024,
    private val iterations: Int = 2,
    private val parallelism: Int = 1,
    /**
     * Combien de calculs Argon2id en même temps, au plus. Chacun prend 19 Mio : sans limite, une rafale
     * d'inscriptions ou de connexions ferait manquer de mémoire au serveur. Les autres attendent leur tour.
     */
    maxConcurrent: Int = 2,
) {
    private val random = SecureRandom()
    private val slots = Semaphore(maxConcurrent)

    /**
     * Un hachage Argon2id d'un mot de passe tiré au hasard : comparé quand l'adresse n'a pas de compte,
     * pour que la réponse prenne le même temps qu'avec un mot de passe faux (comme `DUMMY_HASH` de la 0.20).
     */
    private val dummyHash: String by lazy { hash(Base64.getEncoder().encodeToString(ByteArray(16).also(random::nextBytes))) }

    fun hash(password: String): String {
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val out = argon2(password, salt, memoryKib, iterations, parallelism, HASH_BYTES)
        return "${currentPrefix()}${b64(salt)}\$${b64(out)}"
    }

    /** Vrai si [password] correspond à [hash]. `hash = null` (adresse inconnue) : même travail, toujours faux. */
    fun verify(password: String, hash: String?): Boolean {
        val ok = runCatching { check(password, hash ?: dummyHash) }.getOrDefault(false)
        return hash != null && ok
    }

    /**
     * Vrai si le mot de passe saisi correspond au hachage du compte (connexion, mot de passe actuel).
     * Un mot de passe plus long que [PasswordPolicy.MAX_LENGTH] n'est pas haché : il ne peut pas être bon.
     */
    fun matches(candidate: String, hash: String?): Boolean =
        PasswordPolicy.check(candidate) != PasswordPolicy.Problem.TOO_LONG && verify(candidate, hash)

    /** Vrai si le hachage doit être refait avec les réglages actuels (bcrypt de la 0.20, ou d'autres réglages). */
    fun needsRehash(hash: String): Boolean = !hash.startsWith(currentPrefix())

    private fun currentPrefix() = "\$argon2id\$v=19\$m=$memoryKib,t=$iterations,p=$parallelism\$"

    private fun check(password: String, hash: String): Boolean = when {
        hash.startsWith("\$argon2id\$") -> checkArgon2(password, hash)
        BCRYPT.matches(hash) -> OpenBSDBCrypt.checkPassword(hash, password.toCharArray())
        else -> false
    }

    private fun checkArgon2(password: String, hash: String): Boolean {
        // $argon2id$v=19$m=19456,t=2,p=1$<sel>$<hachage>
        val parts = hash.split('$')
        if (parts.size != 6 || parts[2] != "v=19") return false
        val params = parts[3].split(',').associate { it.substringBefore('=') to it.substringAfter('=').toIntOrNull() }
        val m = params["m"] ?: return false
        val t = params["t"] ?: return false
        val p = params["p"] ?: return false
        // Des réglages absurdes dans la base ne doivent pas bloquer le serveur.
        if (m !in 8..MAX_MEMORY_KIB || t !in 1..10 || p !in 1..4) return false
        val salt = unb64(parts[4]) ?: return false
        val expected = unb64(parts[5]) ?: return false
        if (salt.size < 8 || expected.size !in 16..64) return false
        val actual = argon2(password, salt, m, t, p, expected.size)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun argon2(password: String, salt: ByteArray, m: Int, t: Int, p: Int, length: Int): ByteArray {
        slots.acquire()
        try {
            return computeArgon2(password, salt, m, t, p, length)
        } finally {
            slots.release()
        }
    }

    private fun computeArgon2(password: String, salt: ByteArray, m: Int, t: Int, p: Int, length: Int): ByteArray {
        val params = Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
            .withVersion(Argon2Parameters.ARGON2_VERSION_13)
            .withMemoryAsKB(m)
            .withIterations(t)
            .withParallelism(p)
            .withSalt(salt)
            .build()
        val out = ByteArray(length)
        Argon2BytesGenerator().apply { init(params) }.generateBytes(password.toByteArray(Charsets.UTF_8), out)
        return out
    }

    private fun b64(bytes: ByteArray) = Base64.getEncoder().withoutPadding().encodeToString(bytes)

    private fun unb64(text: String): ByteArray? = runCatching { Base64.getDecoder().decode(text) }.getOrNull()

    private companion object {
        const val SALT_BYTES = 16
        const val HASH_BYTES = 32
        const val MAX_MEMORY_KIB = 64 * 1024
        val BCRYPT = Regex("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}")
    }
}
