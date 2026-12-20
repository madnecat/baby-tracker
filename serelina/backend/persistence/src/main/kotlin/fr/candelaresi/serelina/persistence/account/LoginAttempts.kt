package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.persistence.schema.LoginAttemptsTable
import org.jetbrains.exposed.v1.core.TextColumnType
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import java.time.Instant
import java.util.UUID

// La table `login_attempts` : la limitation des tentatives, en base pour marcher avec plusieurs instances
// de l'app (dans la 0.20, elle vivait en mémoire). `key` est toujours un HMAC calculé par l'app
// (clé secrète du serveur), jamais une adresse IP ou un e-mail en clair (base-de-donnees.md, point 7).

/**
 * Verrouille la clé jusqu'à la fin de la transaction (`pg_advisory_xact_lock`) : les tentatives
 * simultanées sur la même clé se comptent l'une après l'autre, même entre deux instances de l'app.
 *
 * Seul SQL écrit en texte de ce fichier : un verrou « conseillé » est une fonction propre à PostgreSQL,
 * sans table, que le DSL ne décrit pas. La clé reste un paramètre, jamais collée dans le texte.
 */
fun JdbcTransaction.lockAttemptKey(key: String) {
    exec("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", listOf(TextColumnType() to key)) { }
}

/** Note une tentative ; renvoie son identifiant, pour pouvoir la retirer. */
fun JdbcTransaction.recordAttempt(key: String, now: Instant): UUID {
    val attempt = UUID.randomUUID()
    LoginAttemptsTable.insert {
        it[id] = attempt
        it[LoginAttemptsTable.key] = key
        it[attemptedAt] = now
    }
    return attempt
}

/** Les tentatives de cette clé depuis [since], la plus ancienne d'abord. */
fun JdbcTransaction.attemptsSince(key: String, since: Instant): List<Instant> =
    LoginAttemptsTable.select(LoginAttemptsTable.attemptedAt)
        .where { (LoginAttemptsTable.key eq key) and (LoginAttemptsTable.attemptedAt greater since) }
        .orderBy(LoginAttemptsTable.attemptedAt)
        .map { it[LoginAttemptsTable.attemptedAt] }

fun JdbcTransaction.deleteAttempt(id: UUID) {
    LoginAttemptsTable.deleteWhere { LoginAttemptsTable.id eq id }
}

/** Efface les tentatives d'avant [before] (24 heures : l'adresse IP est une donnée personnelle). */
fun JdbcTransaction.purgeAttempts(before: Instant): Int =
    LoginAttemptsTable.deleteWhere { attemptedAt less before }
