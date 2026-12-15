package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.attemptsSince
import fr.candelaresi.serelina.persistence.account.deleteAttempt
import fr.candelaresi.serelina.persistence.account.lockAttemptKey
import fr.candelaresi.serelina.persistence.account.purgeAttempts
import fr.candelaresi.serelina.persistence.account.recordAttempt
import java.time.Clock
import java.time.Instant
import java.util.UUID
import kotlin.time.toJavaDuration

/**
 * La limitation des tentatives (reprise de `loginThrottle.js` de la 0.20), avec un compteur en base
 * (`login_attempts`) pour marcher avec plusieurs instances de l'app.
 *
 * Une tentative est **notée avant** la vérification : deux essais lancés en même temps ne passent pas
 * tous les deux. Si la limite est déjà atteinte, elle est retirée et la requête est refusée
 * (`TOO_MANY_ATTEMPTS`). Pour la connexion, une tentative réussie est ensuite retirée ([forgive]) :
 * seuls les échecs comptent.
 */
class AttemptLimiter(
    private val database: Database,
    private val keys: AttemptKeys,
    private val clock: Clock,
) {
    /** Une tentative notée, à retirer si elle a réussi. */
    class Attempt internal constructor(internal val id: UUID)

    /** Note une tentative pour [value] (adresse IP, compte, e-mail), ou refuse avec `TOO_MANY_ATTEMPTS`. */
    fun take(limit: AttemptLimit, value: String): Attempt =
        tryTake(limit, value) ?: throw ApiException(ErrorCode.TOO_MANY_ATTEMPTS, "Too many attempts, try again later")

    /** Comme [take], mais `null` au lieu de refuser : pour une route qui répond pareil quand la limite est atteinte. */
    fun tryTake(limit: AttemptLimit, value: String): Attempt? {
        val now = Instant.now(clock)
        val key = keys.of(limit.name, value)
        val since = now.minus(limit.window.toJavaDuration())
        val id = database.central {
            // Ménage au passage, sans tâche planifiée : rien ne reste plus de 24 heures.
            purgeAttempts(now.minus(AttemptLimit.RETENTION.toJavaDuration()))
            // Un verrou par clé, jusqu'à la fin de la transaction : deux essais simultanés se comptent
            // l'un après l'autre, même sur deux instances de l'app.
            lockAttemptKey(key)
            val id = recordAttempt(key, now)
            val count = attemptsSince(key, since).size
            if (count > limit.max) {
                deleteAttempt(id)
                null
            } else {
                id
            }
        } ?: return null
        return Attempt(id)
    }

    /** La tentative a réussi : elle ne compte plus. */
    fun forgive(attempt: Attempt) {
        database.central { deleteAttempt(attempt.id) }
    }
}
