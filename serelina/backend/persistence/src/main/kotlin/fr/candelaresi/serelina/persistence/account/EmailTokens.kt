package fr.candelaresi.serelina.persistence.account

import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import java.util.UUID

// La table `email_tokens` : liens de confirmation d'adresse (B-103) et de mot de passe oublié (B-104).
// Seul le hachage SHA-256 du jeton est en base (EmailToken.hash, dans l'app).

enum class EmailTokenPurpose(val code: String) {
    VERIFY_EMAIL("verify_email"),
    RESET_PASSWORD("reset_password"),
}

fun JdbcTransaction.insertEmailToken(tokenHash: String, accountId: UUID, purpose: EmailTokenPurpose, expiresAt: Instant, now: Instant) {
    update(
        "INSERT INTO email_tokens (token_hash, account_id, purpose, expires_at, created_at) VALUES (?, ?, ?, ?, ?)",
        tokenHash, accountId, purpose.code, expiresAt, now,
    )
}

/** Les anciens liens de ce compte ne marchent plus (nouvelle inscription, nouveau lien demandé). */
fun JdbcTransaction.revokeEmailTokens(accountId: UUID, purpose: EmailTokenPurpose, now: Instant): Int =
    update(
        "UPDATE email_tokens SET used_at = ? WHERE account_id = ? AND purpose = ? AND used_at IS NULL",
        now, accountId, purpose.code,
    )

/**
 * Utilise le lien : le compte qu'il vise, ou `null` s'il est inconnu, déjà utilisé ou expiré.
 *
 * **Usage unique garanti par la base** (base-de-donnees.md, « Sécurité du modèle », point 9) : une seule
 * requête vérifie et marque. Deux clics en même temps : le second attend le premier, puis ne trouve
 * plus de ligne `used_at IS NULL`.
 */
fun JdbcTransaction.consumeEmailToken(tokenHash: String, purpose: EmailTokenPurpose, now: Instant): UUID? =
    queryOne(
        """UPDATE email_tokens SET used_at = ?
           WHERE token_hash = ? AND purpose = ? AND used_at IS NULL AND expires_at > ?
           RETURNING account_id""",
        now, tokenHash, purpose.code, now,
    ) { it.getObject("account_id", UUID::class.java) }
