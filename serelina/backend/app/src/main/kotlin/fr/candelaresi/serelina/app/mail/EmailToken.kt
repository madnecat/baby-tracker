package fr.candelaresi.serelina.app.mail

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.HexFormat

/**
 * Les jetons des liens envoyés par e-mail (docs/v1/tests.md, « Liens à usage unique » ;
 * docs/v1/base-de-donnees.md, table `email_tokens`). B-103 et B-104 s'en servent :
 * [generate] pour le lien de l'e-mail, [hash] pour la colonne `email_tokens.token_hash`.
 * Le jeton lui-même n'est jamais stocké.
 */
object EmailToken {
    private val random = SecureRandom()
    private val format = Regex("[A-Za-z0-9_-]{22,128}")

    /** 32 octets au hasard (256 bits), en base64url sans `=` : 43 caractères, sûrs dans un lien. */
    fun generate(): String {
        val bytes = ByteArray(32).also(random::nextBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /** Le SHA-256 du jeton, en hexadécimal (64 caractères) : ce qui va en base. */
    fun hash(token: String): String =
        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.US_ASCII)))

    /** base64url, 22 caractères au moins (128 bits). Tout autre texte est refusé avant d'aller plus loin. */
    fun isWellFormed(token: String): Boolean = format.matches(token)
}
