package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.schema.SessionsTable
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant

// La table `sessions` (api.md, « Authentification »). Seul le hachage SHA-256 du jeton est stocké :
// qui lit une sauvegarde n'y trouve rien qui permette de se connecter (comme la 0.20).

data class SessionRow(val accountId: AccountId, val lastUsedAt: Instant, val expiresAt: Instant)

fun JdbcTransaction.insertSession(tokenHash: String, accountId: AccountId, now: Instant, expiresAt: Instant) {
    SessionsTable.insert {
        it[SessionsTable.tokenHash] = tokenHash
        it[SessionsTable.accountId] = accountId
        it[createdAt] = now
        it[lastUsedAt] = now
        it[SessionsTable.expiresAt] = expiresAt
    }
}

/** La session de ce jeton, si elle n'a pas expiré. */
fun JdbcTransaction.findSession(tokenHash: String, now: Instant): SessionRow? =
    SessionsTable.select(SessionsTable.accountId, SessionsTable.lastUsedAt, SessionsTable.expiresAt)
        .where { (SessionsTable.tokenHash eq tokenHash) and (SessionsTable.expiresAt greater now) }
        .singleOrNull()
        ?.let { SessionRow(it[SessionsTable.accountId], it[SessionsTable.lastUsedAt], it[SessionsTable.expiresAt]) }

/** La session sert encore : son expiration est repoussée. */
fun JdbcTransaction.touchSession(tokenHash: String, now: Instant, expiresAt: Instant) {
    SessionsTable.update({ SessionsTable.tokenHash eq tokenHash }) {
        it[lastUsedAt] = now
        it[SessionsTable.expiresAt] = expiresAt
    }
}

fun JdbcTransaction.deleteSession(tokenHash: String) {
    SessionsTable.deleteWhere { SessionsTable.tokenHash eq tokenHash }
}

/** « Me déconnecter de mes autres appareils » : toutes les sessions du compte sauf celle-ci (`deleteOtherSessions` de la 0.20). */
fun JdbcTransaction.deleteOtherSessions(accountId: AccountId, keepTokenHash: String): Int =
    SessionsTable.deleteWhere { (SessionsTable.accountId eq accountId) and (tokenHash neq keepTokenHash) }

/** Toutes les sessions du compte (blocage par l'administration, B-114). */
fun JdbcTransaction.deleteAllSessions(accountId: AccountId): Int =
    SessionsTable.deleteWhere { SessionsTable.accountId eq accountId }

/** Le dernier usage de l'app par ce compte, d'après ses sessions encore ouvertes ; `null` s'il n'en a pas (B-114). */
fun JdbcTransaction.lastSessionUse(accountId: AccountId): Instant? {
    val last = SessionsTable.lastUsedAt.max()
    return SessionsTable.select(last).where { SessionsTable.accountId eq accountId }.single()[last]
}

/** Les sessions expirées, effacées au passage (pas de tâche planifiée), au plus [limit] à la fois. */
fun JdbcTransaction.deleteExpiredSessions(now: Instant, limit: Int = 100): Int {
    val expired = SessionsTable.select(SessionsTable.tokenHash).where { SessionsTable.expiresAt lessEq now }.limit(limit)
    return SessionsTable.deleteWhere { tokenHash inSubQuery expired }
}
