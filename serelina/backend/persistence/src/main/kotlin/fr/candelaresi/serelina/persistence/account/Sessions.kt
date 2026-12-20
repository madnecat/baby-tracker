package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.persistence.queryOne
import fr.candelaresi.serelina.persistence.update
import fr.candelaresi.serelina.persistence.instant
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import fr.candelaresi.serelina.domain.AccountId
import java.time.Instant
import java.util.UUID

// La table `sessions` (api.md, « Authentification »). Seul le hachage SHA-256 du jeton est stocké :
// qui lit une sauvegarde n'y trouve rien qui permette de se connecter (comme la 0.20).

data class SessionRow(val accountId: AccountId, val lastUsedAt: Instant, val expiresAt: Instant)

fun JdbcTransaction.insertSession(tokenHash: String, accountId: AccountId, now: Instant, expiresAt: Instant) {
    update(
        "INSERT INTO sessions (token_hash, account_id, created_at, last_used_at, expires_at) VALUES (?, ?, ?, ?, ?)",
        tokenHash, accountId.value, now, now, expiresAt,
    )
}

/** La session de ce jeton, si elle n'a pas expiré. */
fun JdbcTransaction.findSession(tokenHash: String, now: Instant): SessionRow? =
    queryOne("SELECT account_id, last_used_at, expires_at FROM sessions WHERE token_hash = ? AND expires_at > ?", tokenHash, now) {
        SessionRow(AccountId(it.getObject("account_id", UUID::class.java)), it.instant("last_used_at")!!, it.instant("expires_at")!!)
    }

/** La session sert encore : son expiration est repoussée. */
fun JdbcTransaction.touchSession(tokenHash: String, now: Instant, expiresAt: Instant) {
    update("UPDATE sessions SET last_used_at = ?, expires_at = ? WHERE token_hash = ?", now, expiresAt, tokenHash)
}

fun JdbcTransaction.deleteSession(tokenHash: String) {
    update("DELETE FROM sessions WHERE token_hash = ?", tokenHash)
}

/** « Me déconnecter de mes autres appareils » : toutes les sessions du compte sauf celle-ci (`deleteOtherSessions` de la 0.20). */
fun JdbcTransaction.deleteOtherSessions(accountId: AccountId, keepTokenHash: String): Int =
    update("DELETE FROM sessions WHERE account_id = ? AND token_hash <> ?", accountId.value, keepTokenHash)

/** Toutes les sessions du compte (blocage par l'administration, B-114). */
fun JdbcTransaction.deleteAllSessions(accountId: AccountId): Int =
    update("DELETE FROM sessions WHERE account_id = ?", accountId.value)

/** Les sessions expirées, effacées au passage (pas de tâche planifiée). */
fun JdbcTransaction.deleteExpiredSessions(now: Instant, limit: Int = 100): Int =
    update("DELETE FROM sessions WHERE token_hash IN (SELECT token_hash FROM sessions WHERE expires_at <= ? LIMIT ?)", now, limit)
