package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.auth.EmailLinks.consumeLink
import fr.candelaresi.serelina.app.auth.EmailLinks.issueLink
import fr.candelaresi.serelina.app.auth.EmailLinks.peekLink
import fr.candelaresi.serelina.app.household.Joining.settleVerifiedAccount
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.app.mail.EmailLanguage
import fr.candelaresi.serelina.app.mail.EmailToken
import fr.candelaresi.serelina.app.mail.TransactionalEmails
import fr.candelaresi.serelina.contract.PasswordResetConfirmRequest
import fr.candelaresi.serelina.contract.PasswordResetInspectRequest
import fr.candelaresi.serelina.contract.PasswordResetInspectResponse
import fr.candelaresi.serelina.contract.PasswordResetRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.EmailTokenPurpose
import fr.candelaresi.serelina.persistence.account.deleteAllSessions
import fr.candelaresi.serelina.persistence.account.deleteExpiredEmailTokens
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.account.findAccountByEmail
import fr.candelaresi.serelina.persistence.account.lockAccount
import fr.candelaresi.serelina.persistence.account.saveAccount
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import java.time.Clock
import java.time.Instant

/**
 * Mot de passe oublié (B-104 ; docs/v1/api.md, « Compte et connexion » ; écrans H7.11 à H7.15) :
 * demander le lien, le vérifier, choisir le nouveau mot de passe.
 *
 * Toutes ces fonctions bloquent (base, Argon2id) : les routes les appellent hors du fil de Ktor.
 */
class PasswordResetService(
    private val database: Database,
    private val emails: TransactionalEmails,
    private val hasher: PasswordHasher,
    private val limiter: AttemptLimiter,
    private val sessions: SessionService,
    private val clock: Clock,
) {
    /**
     * `POST /auth/password-reset`. Toujours `202`, que l'adresse ait un compte ou non (un jeton est tiré
     * dans les deux cas ; seule l'écriture du lien en base diffère, un écart de temps négligeable).
     * Un compte bloqué ne reçoit rien. Le lien vaut 1 heure ; un nouveau lien annule le précédent.
     * Une deuxième demande dans la minute pour la même adresse répond aussi `202`, sans e-mail (H7.12 :
     * même message dans tous les cas) ; seule la limite par adresse IP répond `TOO_MANY_ATTEMPTS`.
     */
    fun request(request: PasswordResetRequest, clientIp: String) {
        val email = EmailAddress.parse(request.email) ?: invalid("email", "E-mail address is not valid")
        limiter.take(AttemptLimit.EMAILS_PER_IP, clientIp)
        limiter.tryTake(AttemptLimit.PASSWORD_RESET_EMAIL_PER_ADDRESS, email.key()) ?: return
        val token = EmailToken.generate()
        val now = Instant.now(clock)
        val account = database.central {
            // Avant de chercher le compte : le même travail, que l'adresse en ait un ou non.
            deleteExpiredEmailTokens(now)
            val account = findAccountByEmail(email)?.takeIf { !it.isBlocked } ?: return@central null
            issueLink(account.id, EmailTokenPurpose.RESET_PASSWORD, token, now)
            account
        } ?: return
        emails.sendPasswordReset(
            to = account.email,
            displayName = account.displayName,
            language = EmailLanguage.fromCode(account.language),
            token = token,
        )
    }

    /** `POST /auth/password-reset/inspect` : l'adresse du compte, sans utiliser le lien ; sinon `TOKEN_INVALID`. */
    fun inspect(request: PasswordResetInspectRequest, clientIp: String): PasswordResetInspectResponse {
        val attempt = limiter.take(AttemptLimit.RESET_LINK_PER_IP, clientIp)
        val now = Instant.now(clock)
        val account = database.central {
            peekLink(request.token, EmailTokenPurpose.RESET_PASSWORD, now)?.let { findAccount(it) }
        } ?: throw tokenInvalid()
        if (account.isBlocked) throw blocked()
        limiter.forgive(attempt)
        return PasswordResetInspectResponse(email = account.email.value)
    }

    /**
     * `POST /auth/password-reset/confirm`. Utilise le lien, change le mot de passe, confirme l'adresse
     * (le lien l'a prouvée ; le foyer est alors créé avec le fuseau envoyé, comme à la confirmation),
     * ferme **toutes** les sessions du compte, puis en ouvre une nouvelle pour cet appareil.
     * Cette ouverture est une seconde transaction : si elle échouait, le mot de passe resterait changé et
     * le parent n'aurait qu'à se connecter.
     */
    fun confirm(request: PasswordResetConfirmRequest, clientIp: String): OpenedSession {
        checkNewPassword(request.newPassword, "newPassword")
        val timezone = HouseholdTimezone.parse(request.timezone)
            ?: invalid("timezone", "Timezone must be an IANA region, like Europe/Paris")
        val attempt = limiter.take(AttemptLimit.RESET_LINK_PER_IP, clientIp)
        val newHash = hasher.hash(request.newPassword)
        val now = Instant.now(clock)
        val result = database.central {
            val id = consumeLink(request.token, EmailTokenPurpose.RESET_PASSWORD, now) ?: return@central null
            val account = lockAccount(id) ?: return@central null
            if (account.isBlocked) throw blocked()
            saveAccount(account.resetPassword(newHash, now), now)
            // Le lien vient de confirmer l'adresse : le foyer du parent est créé, comme à la confirmation. L'invitation
            // notée à l'inscription n'est pas utilisée ici ([settleVerifiedAccount]).
            val justVerified = !account.isVerified
            if (justVerified) settleVerifiedAccount(account, timezone, now, useInvitation = false)
            val ended = deleteAllSessions(id)
            publishLive(LiveSignal.Access(id))
            ResetDone(id, ended, justVerified)
        } ?: throw tokenInvalid()
        limiter.forgive(attempt)
        withAccount(result.accountId) {
            if (result.justVerified) AppLog.info(LogEvent.ACCOUNT_VERIFIED)
            AppLog.info(LogEvent.AUTH_PASSWORD_RESET, LogField.SESSIONS_ENDED to result.sessionsEnded)
        }
        return sessions.open(result.accountId)
    }

    private class ResetDone(val accountId: AccountId, val sessionsEnded: Int, val justVerified: Boolean)
}
