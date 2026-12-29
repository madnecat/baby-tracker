package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.app.mail.EmailToken
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.domain.account.SessionRules
import fr.candelaresi.serelina.domain.account.SignInRefusal
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.deleteAllSessions
import fr.candelaresi.serelina.persistence.account.deleteExpiredEmailTokens
import fr.candelaresi.serelina.persistence.account.deleteExpiredSessions
import fr.candelaresi.serelina.persistence.account.deleteOtherSessions
import fr.candelaresi.serelina.persistence.account.deleteSession
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.account.findAccountByEmail
import fr.candelaresi.serelina.persistence.account.findSession
import fr.candelaresi.serelina.persistence.account.insertSession
import fr.candelaresi.serelina.persistence.account.lockAccount
import fr.candelaresi.serelina.persistence.account.touchSession
import fr.candelaresi.serelina.persistence.account.updatePasswordHash
import fr.candelaresi.serelina.persistence.live.LiveSignal
import fr.candelaresi.serelina.persistence.live.publishLive
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant
import kotlin.time.toJavaDuration

/** Une session ouverte : le jeton (à mettre dans le cookie ou à rendre à l'app) et le compte. La réponse y ajoute `/me`. */
class OpenedSession(val token: String, val expiresAt: Instant, val accountId: AccountId) {
    override fun toString(): String = "OpenedSession(expiresAt=$expiresAt)"
}

/** La session de la requête en cours. */
data class CurrentSession(val accountId: AccountId, val tokenHash: String) {
    override fun toString(): String = "CurrentSession(accountId=$accountId)"
}

/**
 * Connexion et sessions (B-103 ; docs/v1/api.md, « Compte et connexion » ; tests.md,
 * « Authentification, sessions et liens ») : se connecter, reconnaître la session de chaque requête,
 * se déconnecter.
 *
 * Toutes ces fonctions bloquent (base, Argon2id) : les routes les appellent hors du fil de Ktor.
 */
class SessionService(
    private val database: Database,
    private val hasher: PasswordHasher,
    private val limiter: AttemptLimiter,
    private val clock: Clock,
) {
    /**
     * `POST /auth/login`. `INVALID_CREDENTIALS` sans dire si c'est l'adresse ou le mot de passe ;
     * `EMAIL_NOT_VERIFIED` et `ACCOUNT_BLOCKED` seulement après un mot de passe correct.
     * Un hachage bcrypt de la 0.20 est remplacé par un hachage Argon2id.
     */
    fun login(request: LoginRequest, clientIp: String): OpenedSession {
        if (request.email.isBlank()) invalid("email", "E-mail is required")
        if (request.password.isEmpty()) invalid("password", "Password is required")
        // Une adresse qui n'en est pas une n'a pas de compte : même réponse qu'une adresse inconnue.
        val email = EmailAddress.parse(request.email)
        val attempt = try {
            limiter.take(AttemptLimit.LOGIN_PER_IP, clientIp)
        } catch (e: ApiException) {
            AppLog.warn(LogEvent.AUTH_LOGIN_FAILED, LogField.REASON to "too_many_attempts")
            throw e
        }

        val account = email?.let { database.central { findAccountByEmail(it) } }
        val ok = hasher.matches(request.password, account?.passwordHash)
        if (account == null || !ok) {
            AppLog.info(LogEvent.AUTH_LOGIN_FAILED, LogField.REASON to if (account == null) "unknown_account" else "bad_password")
            throw ApiException(ErrorCode.INVALID_CREDENTIALS, "E-mail or password is wrong")
        }
        limiter.forgive(attempt)

        when (account.signInRefusal()) {
            SignInRefusal.UNVERIFIED -> {
                withAccount(account.id) { AppLog.info(LogEvent.AUTH_LOGIN_FAILED, LogField.REASON to "unverified") }
                throw ApiException(ErrorCode.EMAIL_NOT_VERIFIED, "E-mail address is not verified yet")
            }
            SignInRefusal.BLOCKED -> {
                withAccount(account.id) { AppLog.info(LogEvent.AUTH_LOGIN_FAILED, LogField.REASON to "blocked") }
                throw blocked()
            }
            null -> Unit
        }
        val newHash = if (hasher.needsRehash(account.passwordHash)) hasher.hash(request.password) else null
        val session = openAfterPassword(account, newHash)
            ?: throw ApiException(ErrorCode.INVALID_CREDENTIALS, "E-mail or password is wrong")
        withAccount(account.id) { AppLog.info(LogEvent.AUTH_LOGIN_SUCCEEDED) }
        return session
    }

    /** Ouvre une session de 90 jours (à la connexion, ou au lien de confirmation de [SignupService]), repoussés à chaque usage, et fait le ménage des sessions expirées. */
    fun open(accountId: AccountId): OpenedSession = database.central { insertNewSession(accountId, Instant.now(clock)) }

    /**
     * La session d'une connexion, ou `null` si le mot de passe a changé pendant qu'on le vérifiait : l'ancien ne doit ni
     * ouvrir une session, ni revenir en base par son nouveau hachage [newHash].
     */
    private fun openAfterPassword(verified: Account, newHash: String?): OpenedSession? = database.central {
        if (lockAccount(verified.id)?.passwordHash != verified.passwordHash) return@central null
        val now = Instant.now(clock)
        if (newHash != null) updatePasswordHash(verified.id, newHash, now)
        insertNewSession(verified.id, now)
    }

    private fun JdbcTransaction.insertNewSession(accountId: AccountId, now: Instant): OpenedSession {
        val token = EmailToken.generate()
        val expiresAt = now.plus(SessionRules.IDLE_LIFETIME.toJavaDuration())
        deleteExpiredSessions(now)
        deleteExpiredEmailTokens(now)
        insertSession(EmailToken.hash(token), accountId, now, expiresAt)
        return OpenedSession(token, expiresAt, accountId)
    }

    /**
     * La session du jeton reçu (cookie ou `Bearer`), ou `UNAUTHENTICATED`. Un compte bloqué perd toutes
     * ses sessions ici, à sa prochaine requête (le blocage est revérifié à chaque requête, tests.md).
     * Renvoie aussi la nouvelle date d'expiration quand elle vient d'être repoussée, pour le cookie.
     */
    fun authenticate(token: String?): Pair<CurrentSession, Instant?> {
        if (token == null || !EmailToken.isWellFormed(token)) throw unauthenticated()
        val hash = EmailToken.hash(token)
        val now = Instant.now(clock)
        return database.central {
            val session = findSession(hash, now) ?: throw unauthenticated()
            val account = findAccount(session.accountId) ?: throw unauthenticated()
            if (account.signInRefusal() == SignInRefusal.BLOCKED) {
                deleteAllSessions(account.id)
                publishLive(LiveSignal.Access(account.id))
                return@central null
            }
            var refreshed: Instant? = null
            if (SessionRules.needsRefresh(session.lastUsedAt.toEpochMilli(), now.toEpochMilli())) {
                refreshed = now.plus(SessionRules.IDLE_LIFETIME.toJavaDuration())
                touchSession(hash, now, refreshed)
            }
            CurrentSession(account.id, hash) to refreshed
        } ?: throw blocked()
    }

    /**
     * La session [tokenHash] est-elle encore ouverte, sur un compte non bloqué ? Pour le temps réel, qui la
     * revérifie pendant que la connexion dure (B-107). Ne la prolonge pas.
     */
    fun isStillOpen(tokenHash: String): Boolean {
        val now = Instant.now(clock)
        return database.central {
            val session = findSession(tokenHash, now) ?: return@central false
            findAccount(session.accountId)?.let { it.signInRefusal() != SignInRefusal.BLOCKED } ?: false
        }
    }

    /** `POST /auth/logout` : ferme cette session. */
    fun logout(session: CurrentSession) {
        database.central {
            deleteSession(session.tokenHash)
            // Le temps réel de cette session se ferme (api.md « Temps réel »).
            publishLive(LiveSignal.Access(session.accountId))
        }
        withAccount(session.accountId) { AppLog.info(LogEvent.AUTH_LOGOUT) }
    }

    /** `POST /auth/logout-others` : « Me déconnecter de mes autres appareils ». */
    fun logoutOthers(session: CurrentSession) {
        val ended = database.central {
            deleteOtherSessions(session.accountId, session.tokenHash).also { publishLive(LiveSignal.Access(session.accountId)) }
        }
        withAccount(session.accountId) { AppLog.info(LogEvent.AUTH_LOGOUT_OTHERS, LogField.SESSIONS_ENDED to ended) }
    }
}
