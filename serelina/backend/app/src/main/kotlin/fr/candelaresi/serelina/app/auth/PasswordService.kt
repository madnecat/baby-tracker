package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.contract.ChangePasswordRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.deleteOtherSessions
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.account.lockAccount
import fr.candelaresi.serelina.persistence.account.updatePasswordHash
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import java.time.Clock
import java.time.Instant

/**
 * Le mot de passe d'un compte connecté (B-103). Le mot de passe oublié, par lien : [PasswordResetService] (B-104).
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
        // Avant le nouveau mot de passe, pour nommer le premier champ faux ([confirmPassword] le revérifie).
        if (request.currentPassword.isEmpty()) invalid("currentPassword", "Current password is required")
        checkNewPassword(request.newPassword, "newPassword")
        val confirmed = confirmPassword(session.accountId, request.currentPassword, "currentPassword")
        val newHash = hasher.hash(request.newPassword)
        val ended = database.central {
            // Changé pendant le hachage (mot de passe oublié) : celui qu'on vient de vérifier ne vaut plus.
            if (lockAccount(session.accountId)?.passwordHash != confirmed.passwordHash) return@central null
            // Le mot de passe seul : un réglage changé pendant le hachage (`PATCH /me`, B-113) n'est pas écrasé.
            updatePasswordHash(session.accountId, newHash, Instant.now(clock))
            deleteOtherSessions(session.accountId, session.tokenHash).also { publishLive(LiveSignal.Access(session.accountId)) }
        } ?: throw ApiException(ErrorCode.CURRENT_PASSWORD_WRONG, "Current password is wrong", field = "currentPassword")
        withAccount(session.accountId) { AppLog.info(LogEvent.AUTH_PASSWORD_CHANGED, LogField.SESSIONS_ENDED to ended) }
    }

    /**
     * Le mot de passe redemandé à un compte connecté avant un geste sensible (changer le mot de passe, supprimer
     * le compte B-113, une action d'administration B-114), ou l'erreur [wrong] sur le champ [field]. 5 faux par compte en 15 minutes.
     * Renvoie le compte tel qu'il a été vérifié.
     */
    fun confirmPassword(accountId: AccountId, password: String, field: String, wrong: ErrorCode = ErrorCode.CURRENT_PASSWORD_WRONG): Account {
        if (password.isEmpty()) invalid(field, "Current password is required")
        val attempt = limiter.take(AttemptLimit.PASSWORD_CHANGE_PER_ACCOUNT, accountId.value.toString())
        val account = database.central { findAccount(accountId) } ?: throw unauthenticated()
        if (!hasher.matches(password, account.passwordHash)) {
            throw ApiException(wrong, "Current password is wrong", field = field)
        }
        limiter.forgive(attempt)
        return account
    }
}
