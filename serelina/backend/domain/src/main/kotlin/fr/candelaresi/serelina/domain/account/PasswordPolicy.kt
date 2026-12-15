package fr.candelaresi.serelina.domain.account

/**
 * La règle des mots de passe (docs/v1/tests.md, « Mots de passe » ; base-de-donnees.md, `accounts`).
 *
 * 12 caractères au moins, comme la 0.20 (`passwordPolicyError` de `server/src/auth.js`). Argon2id
 * n'a pas la limite de 72 octets de bcrypt : la borne haute ne sert qu'à ne pas faire hacher un
 * texte énorme à chaque connexion.
 */
object PasswordPolicy {
    const val MIN_LENGTH = 12
    const val MAX_LENGTH = 1024

    enum class Problem { TOO_SHORT, TOO_LONG }

    /** `null` si le mot de passe convient. La longueur se compte en caractères, pas en octets. */
    fun check(password: String): Problem? {
        val length = password.codePointCount(0, password.length)
        return when {
            length < MIN_LENGTH -> Problem.TOO_SHORT
            length > MAX_LENGTH -> Problem.TOO_LONG
            else -> null
        }
    }
}
