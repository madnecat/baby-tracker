package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.contract.ChangePasswordRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.domain.account.PasswordPolicy
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.deleteOtherSessions
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.account.updatePasswordHash
import java.time.Clock
import java.time.Instant

/**
 * Le mot de passe d'un compte connecté (B-103). B-104 (mot de passe oublié) ajoutera ici la
 * réinitialisation par lien.
 *
 * Toutes ces fonctions bloquent (base, Argon2id) : les routes les appellent hors du fil de Ktor.
 */
class PasswordService(
    private val database: Database,
    private val hasher: PasswordHasher,
    private val limiter: AttemptLimiter,
    private val clock: Clock,
) {
    /**
     * `POST /me/password` : le mot de passe actuel, puis le nouveau (décision de Thomas du 14 décembre).
     * Ferme les autres sessions ; celle-ci reste ouverte. 5 « mot de passe actuel » faux en 15 minutes
     * au plus, par compte (une session volée ne devine pas le mot de passe).
     */
    fun changePassword(session: CurrentSession, request: ChangePasswordRequest) {
        if (request.currentPassword.isEmpty()) invalid("currentPassword", "Current password is required")
        checkNewPassword(request.newPassword, "newPassword")
        val attempt = limiter.take(AttemptLimit.PASSWORD_CHANGE_PER_ACCOUNT, session.accountId.value.toString())
        val account = database.central { findAccount(session.accountId) } ?: throw unauthenticated()
        val tooLong = PasswordPolicy.check(request.currentPassword) == PasswordPolicy.Problem.TOO_LONG
        if (tooLong || !hasher.verify(request.currentPassword, account.passwordHash)) {
            throw ApiException(ErrorCode.CURRENT_PASSWORD_WRONG, "Current password is wrong", field = "currentPassword")
        }
        limiter.forgive(attempt)
        val newHash = hasher.hash(request.newPassword)
        val ended = database.central {
            updatePasswordHash(account.id, newHash, Instant.now(clock))
            deleteOtherSessions(account.id, session.tokenHash)
        }
        withAccount(account.id) { AppLog.info(LogEvent.AUTH_PASSWORD_CHANGED, LogField.SESSIONS_ENDED to ended) }
    }
}
