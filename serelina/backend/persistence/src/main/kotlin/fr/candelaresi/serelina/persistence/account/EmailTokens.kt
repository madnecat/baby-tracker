package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.schema.EmailTokensTable
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.updateReturning
import java.time.Instant

// La table `email_tokens` : liens de confirmation d'adresse (B-103) et de mot de passe oublié (B-104).
// Seul le hachage SHA-256 du jeton est en base (EmailToken.hash, dans l'app).

enum class EmailTokenPurpose(val code: String) {
    VERIFY_EMAIL("verify_email"),
    RESET_PASSWORD("reset_password"),
}

fun JdbcTransaction.insertEmailToken(tokenHash: String, accountId: AccountId, purpose: EmailTokenPurpose, expiresAt: Instant, now: Instant) {
    EmailTokensTable.insert {
        it[EmailTokensTable.tokenHash] = tokenHash
        it[EmailTokensTable.accountId] = accountId
        it[EmailTokensTable.purpose] = purpose.code
        it[EmailTokensTable.expiresAt] = expiresAt
        it[createdAt] = now
    }
}

/** Les anciens liens de ce compte ne marchent plus (nouvelle inscription, nouveau lien demandé). */
fun JdbcTransaction.revokeEmailTokens(accountId: AccountId, purpose: EmailTokenPurpose, now: Instant): Int =
    EmailTokensTable.update({
        (EmailTokensTable.accountId eq accountId) and (EmailTokensTable.purpose eq purpose.code) and EmailTokensTable.usedAt.isNull()
    }) {
        it[usedAt] = now
    }

/** Le lien encore valable de ce hachage : pas utilisé, pas expiré. */
private fun validToken(tokenHash: String, purpose: EmailTokenPurpose, now: Instant) =
    (EmailTokensTable.tokenHash eq tokenHash) and (EmailTokensTable.purpose eq purpose.code) and
        EmailTokensTable.usedAt.isNull() and (EmailTokensTable.expiresAt greater now)

/**
 * Utilise le lien : le compte qu'il vise, ou `null` s'il est inconnu, déjà utilisé ou expiré.
 *
 * **Usage unique garanti par la base** (base-de-donnees.md, « Sécurité du modèle », point 9) : une seule
 * requête (`UPDATE … RETURNING`) vérifie et marque. Deux clics en même temps : le second attend le
 * premier, puis ne trouve plus de ligne `used_at IS NULL`.
 */
fun JdbcTransaction.consumeEmailToken(tokenHash: String, purpose: EmailTokenPurpose, now: Instant): AccountId? =
    EmailTokensTable.updateReturning(listOf(EmailTokensTable.accountId), where = { validToken(tokenHash, purpose, now) }) {
        it[usedAt] = now
    }.singleOrNull()?.get(EmailTokensTable.accountId)

/** Le compte que vise un lien encore valable, **sans l'utiliser** (l'écran le vérifie avant de s'afficher). */
fun JdbcTransaction.findValidEmailToken(tokenHash: String, purpose: EmailTokenPurpose, now: Instant): AccountId? =
    EmailTokensTable.select(EmailTokensTable.accountId)
        .where { validToken(tokenHash, purpose, now) }
        .singleOrNull()?.get(EmailTokensTable.accountId)

/** Les liens expirés, utilisés ou non, effacés au passage comme les sessions ([deleteExpiredSessions]). */
fun JdbcTransaction.deleteExpiredEmailTokens(now: Instant, limit: Int = 100): Int {
    val expired = EmailTokensTable.select(EmailTokensTable.tokenHash).where { EmailTokensTable.expiresAt lessEq now }.limit(limit)
    return EmailTokensTable.deleteWhere { tokenHash inSubQuery expired }
}
