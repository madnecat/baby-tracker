package fr.candelaresi.serelina.persistence.account

import fr.candelaresi.serelina.persistence.queryOne
import fr.candelaresi.serelina.persistence.queryList
import fr.candelaresi.serelina.persistence.update
import fr.candelaresi.serelina.persistence.instant
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant
import java.util.UUID

// La table `login_attempts` : la limitation des tentatives, en base pour marcher avec plusieurs instances
// de l'app (dans la 0.20, elle vivait en mémoire). `key` est toujours un HMAC calculé par l'app
// (clé secrète du serveur), jamais une adresse IP ou un e-mail en clair (base-de-donnees.md, point 7).

/**
 * Verrouille la clé jusqu'à la fin de la transaction (`pg_advisory_xact_lock`) : les tentatives
 * simultanées sur la même clé se comptent l'une après l'autre, même entre deux instances de l'app.
 */
fun JdbcTransaction.lockAttemptKey(key: String) {
    queryOne("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", key) { }
}

/** Note une tentative ; renvoie son identifiant, pour pouvoir la retirer. */
fun JdbcTransaction.recordAttempt(key: String, now: Instant): UUID {
    val id = UUID.randomUUID()
    update("INSERT INTO login_attempts (id, key, attempted_at) VALUES (?, ?, ?)", id, key, now)
    return id
}

/** Les tentatives de cette clé depuis [since], et la plus ancienne d'entre elles. */
fun JdbcTransaction.attemptsSince(key: String, since: Instant): List<Instant> =
    queryList("SELECT attempted_at FROM login_attempts WHERE key = ? AND attempted_at > ? ORDER BY attempted_at", key, since) {
        it.instant("attempted_at")!!
    }

fun JdbcTransaction.deleteAttempt(id: UUID) {
    update("DELETE FROM login_attempts WHERE id = ?", id)
}

/** Efface les tentatives d'avant [before] (24 heures : l'adresse IP est une donnée personnelle). */
fun JdbcTransaction.purgeAttempts(before: Instant): Int =
    update("DELETE FROM login_attempts WHERE attempted_at < ?", before)
