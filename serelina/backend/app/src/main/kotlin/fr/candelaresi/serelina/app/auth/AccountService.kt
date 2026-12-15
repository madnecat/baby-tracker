package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.app.mail.EmailLanguage
import fr.candelaresi.serelina.app.mail.EmailToken
import fr.candelaresi.serelina.app.mail.TransactionalEmails
import fr.candelaresi.serelina.contract.ChangePasswordRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MeHousehold
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.ResendVerificationRequest
import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.account.AccountRules
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.domain.account.SignInRefusal
import fr.candelaresi.serelina.domain.account.SignupAgain
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.domain.account.EmailLinkValidity
import fr.candelaresi.serelina.domain.account.PasswordPolicy
import fr.candelaresi.serelina.domain.account.SessionRules
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.account.EmailTokenPurpose
import fr.candelaresi.serelina.persistence.account.consumeEmailToken
import fr.candelaresi.serelina.persistence.account.createHouseholdForParent
import fr.candelaresi.serelina.persistence.account.deleteAbandonedAccounts
import fr.candelaresi.serelina.persistence.account.deleteAllSessions
import fr.candelaresi.serelina.persistence.account.deleteExpiredSessions
import fr.candelaresi.serelina.persistence.account.deleteOtherSessions
import fr.candelaresi.serelina.persistence.account.deleteSession
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.account.findAccountByEmail
import fr.candelaresi.serelina.persistence.account.findHousehold
import fr.candelaresi.serelina.persistence.account.findMembership
import fr.candelaresi.serelina.persistence.account.findSession
import fr.candelaresi.serelina.persistence.account.insertAccount
import fr.candelaresi.serelina.persistence.account.saveAccount
import fr.candelaresi.serelina.persistence.account.insertEmailToken
import fr.candelaresi.serelina.persistence.account.insertSession
import fr.candelaresi.serelina.persistence.account.isAdmin
import fr.candelaresi.serelina.persistence.account.listPersons
import fr.candelaresi.serelina.persistence.account.revokeEmailTokens
import fr.candelaresi.serelina.persistence.account.touchSession
import fr.candelaresi.serelina.persistence.account.updatePasswordHash
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.time.toJavaDuration

/**
 * Comptes et connexion par e-mail (B-103 ; docs/v1/api.md, « Compte et connexion » ; tests.md,
 * « Authentification, sessions et liens »). Le travail des routes de `AuthRoutes.kt`, sans HTTP.
 *
 * Toutes ces fonctions bloquent (base, Argon2id) : les routes les appellent hors du fil de Ktor.
 */
class AccountService(
    private val database: Database,
    private val emails: TransactionalEmails,
    private val hasher: PasswordHasher,
    private val limiter: AttemptLimiter,
    private val clock: Clock,
) {
    /** Une session ouverte : le jeton (à mettre dans le cookie ou à rendre à l'app) et le compte. */
    class OpenedSession(val token: String, val expiresAt: Instant, val accountId: AccountId, val me: MeResponse) {
        override fun toString(): String = "OpenedSession(expiresAt=$expiresAt)"
    }

    /** La session de la requête en cours. */
    data class CurrentSession(val accountId: AccountId, val tokenHash: String) {
        override fun toString(): String = "CurrentSession(accountId=$accountId)"
    }

    // ---- Inscription ----------------------------------------------------------------------------

    /**
     * `POST /auth/signup`. Toujours la même réponse (`202`), que l'adresse ait un compte ou non :
     * - aucune : un compte non confirmé, et l'e-mail de confirmation ;
     * - un compte **non confirmé** : la nouvelle inscription remplace prénom, mot de passe et langue,
     *   et annule les anciens liens (personne ne bloque une adresse en l'inscrivant sans la confirmer) ;
     * - un compte **confirmé** : rien ne change, et l'adresse reçoit « vous avez déjà un compte ».
     * Le mot de passe est haché dans tous les cas : le temps de réponse ne dit rien du compte.
     * Le foyer n'est créé qu'à la confirmation ([verifyEmail]).
     */
    fun signup(request: SignupRequest, clientIp: String) {
        val displayName = AccountRules.normalizeDisplayName(request.displayName)
        if (!AccountRules.isValidDisplayName(displayName)) invalid("displayName", "Display name must be 1 to 100 characters")
        val email = EmailAddress.parse(request.email) ?: invalid("email", "E-mail address is not valid")
        checkNewPassword(request.password, "password")
        if (request.language !in AccountRules.LANGUAGES) invalid("language", "Language must be fr or en")
        if (!request.healthConsent || !request.termsAccepted) {
            throw ApiException(ErrorCode.CONSENT_REQUIRED, "Health data consent and terms must both be accepted")
        }
        // Un e-mail de confirmation par minute et par adresse, que le compte existe ou non ; 20 par heure par IP.
        limiter.take(AttemptLimit.EMAILS_PER_IP, clientIp)
        limiter.take(AttemptLimit.VERIFICATION_EMAIL_PER_ADDRESS, email.key())

        val passwordHash = hasher.hash(request.password)
        val token = EmailToken.generate()
        val now = Instant.now(clock)
        val outcome: SignupOutcome = database.central {
            deleteAbandonedAccounts(now)
            val existing = findAccountByEmail(email)
            if (existing == null) {
                val account = Account.signup(email, passwordHash, displayName, request.language, now)
                insertAccount(account, now)
                insertVerifyToken(account.id, token, now)
                return@central SignupOutcome.Created(account)
            }
            when (val again = existing.signupAgain(passwordHash, displayName, request.language, now)) {
                is SignupAgain.Replaced -> {
                    saveAccount(again.account, now)
                    revokeEmailTokens(existing.id, EmailTokenPurpose.VERIFY_EMAIL, now)
                    insertVerifyToken(existing.id, token, now)
                    SignupOutcome.Replaced(again.account)
                }
                SignupAgain.AlreadyVerified -> SignupOutcome.AlreadyVerified(existing)
            }
        }
        when (outcome) {
            is SignupOutcome.Created -> {
                withAccount(outcome.account.id) { AppLog.info(LogEvent.ACCOUNT_CREATED) }
                sendVerification(outcome.account, token)
            }
            is SignupOutcome.Replaced -> sendVerification(outcome.account, token)
            is SignupOutcome.AlreadyVerified ->
                // L'adresse et le prénom du compte existant, dans sa langue : pas ceux que l'inconnu a tapés.
                emails.sendAccountExists(
                    to = outcome.account.email,
                    displayName = outcome.account.displayName,
                    language = EmailLanguage.fromCode(outcome.account.language),
                )
        }
    }

    private sealed interface SignupOutcome {
        data class Created(val account: Account) : SignupOutcome
        data class Replaced(val account: Account) : SignupOutcome
        data class AlreadyVerified(val account: Account) : SignupOutcome
    }

    private fun sendVerification(account: Account, token: String) {
        emails.sendAddressVerification(
            to = account.email,
            displayName = account.displayName,
            language = EmailLanguage.fromCode(account.language),
            token = token,
        )
    }

    /** `POST /auth/verify-email/resend`. Toujours `202` ; un nouveau lien seulement pour un compte non confirmé. */
    fun resendVerification(request: ResendVerificationRequest, clientIp: String) {
        val email = EmailAddress.parse(request.email) ?: invalid("email", "E-mail address is not valid")
        limiter.take(AttemptLimit.EMAILS_PER_IP, clientIp)
        limiter.take(AttemptLimit.VERIFICATION_EMAIL_PER_ADDRESS, email.key())
        val token = EmailToken.generate()
        val now = Instant.now(clock)
        val account = database.central {
            val account = findAccountByEmail(email)?.takeIf { it.signInRefusal() == SignInRefusal.UNVERIFIED } ?: return@central null
            revokeEmailTokens(account.id, EmailTokenPurpose.VERIFY_EMAIL, now)
            insertVerifyToken(account.id, token, now)
            account
        } ?: return
        sendVerification(account, token)
    }

    /**
     * `POST /auth/verify-email` : le lien de l'e-mail. Confirme l'adresse, crée le foyer du parent
     * (avec le fuseau envoyé par l'app) et ouvre une session : le lien ouvre directement l'app (H7.2 bis).
     * Un lien inconnu, déjà utilisé ou expiré : `TOKEN_INVALID`. `null` : adresse confirmée, mais sans
     * session, parce qu'elle avait été réinscrite avant d'être confirmée (`Account.linkOpensSession`).
     */
    fun verifyEmail(request: VerifyEmailRequest): OpenedSession? {
        val timezone = parseTimezone(request.timezone)
        if (!EmailToken.isWellFormed(request.token)) throw tokenInvalid()
        val now = Instant.now(clock)
        val verified = database.central {
            val id = consumeEmailToken(EmailToken.hash(request.token), EmailTokenPurpose.VERIFY_EMAIL, now)
                ?: return@central null
            val account = findAccount(id) ?: return@central null
            if (account.signInRefusal() == SignInRefusal.BLOCKED) throw blocked()
            saveAccount(account.verify(now), now)
            // Le foyer du parent, s'il n'en a pas encore (B-105 ajoutera l'invitation).
            declare(Database.ACCOUNT_SETTING, id.value.toString())
            if (findMembership(id) == null) createHouseholdForParent(id, account.displayName, timezone, now)
            account
        } ?: throw tokenInvalid()
        withAccount(verified.id) { AppLog.info(LogEvent.ACCOUNT_VERIFIED) }
        return if (verified.linkOpensSession()) openSession(verified.id) else null
    }

    // ---- Connexion --------------------------------------------------------------------------------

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
        // Un mot de passe énorme n'est pas haché : il ne peut pas être bon (PasswordPolicy.MAX_LENGTH).
        val tooLong = PasswordPolicy.check(request.password) == PasswordPolicy.Problem.TOO_LONG
        val ok = !tooLong && hasher.verify(request.password, account?.passwordHash)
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
        if (hasher.needsRehash(account.passwordHash)) {
            val newHash = hasher.hash(request.password)
            database.central { updatePasswordHash(account.id, newHash, Instant.now(clock)) }
        }
        val session = openSession(account.id)
        withAccount(account.id) { AppLog.info(LogEvent.AUTH_LOGIN_SUCCEEDED) }
        return session
    }

    /** Ouvre une session de 90 jours (repoussés à chaque usage) et fait le ménage des sessions expirées. */
    private fun openSession(accountId: AccountId): OpenedSession {
        val token = EmailToken.generate()
        val now = Instant.now(clock)
        val expiresAt = now.plus(SessionRules.IDLE_LIFETIME.toJavaDuration())
        database.central {
            deleteExpiredSessions(now)
            insertSession(EmailToken.hash(token), accountId, now, expiresAt)
        }
        return OpenedSession(token, expiresAt, accountId, me(accountId))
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

    /** `POST /auth/logout` : ferme cette session. */
    fun logout(session: CurrentSession) {
        database.central { deleteSession(session.tokenHash) }
        withAccount(session.accountId) { AppLog.info(LogEvent.AUTH_LOGOUT) }
    }

    /** `POST /auth/logout-others` : « Me déconnecter de mes autres appareils ». */
    fun logoutOthers(session: CurrentSession) {
        val ended = database.central { deleteOtherSessions(session.accountId, session.tokenHash) }
        withAccount(session.accountId) { AppLog.info(LogEvent.AUTH_LOGOUT_OTHERS, LogField.SESSIONS_ENDED to ended) }
    }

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

    // ---- Le compte --------------------------------------------------------------------------------

    /** `GET /me` : le compte, son foyer et les personnes qu'il peut voir (les enfants seulement pour un aidant). */
    fun me(accountId: AccountId): MeResponse {
        val (account, admin) = database.central { (findAccount(accountId) ?: throw unauthenticated()) to isAdmin(accountId) }
        val membership = database.asAccount(accountId) { findMembership(accountId) }
        val household = membership?.let { m ->
            database.inHousehold(m.householdId) {
                val h = findHousehold(m.householdId) ?: return@inHousehold null
                val persons = listPersons(childrenOnly = m.role == "caregiver")
                MeHousehold(
                    id = h.id.value.toString(),
                    timezone = h.timezone,
                    role = m.role,
                    persons = persons.map {
                        MePerson(
                            id = it.id.value.toString(),
                            kind = it.kind,
                            displayName = it.displayName,
                            sex = it.sex,
                            birthDate = it.birthDate?.toString(),
                            dueDate = it.dueDate?.toString(),
                        )
                    },
                )
            }
        }
        return MeResponse(
            id = account.id.value.toString(),
            displayName = account.displayName,
            email = account.email.value,
            language = account.language,
            units = account.units,
            theme = account.theme,
            healthConsentAt = account.healthConsentAt?.toString(),
            isAdmin = admin,
            household = household,
        )
    }

    // ---- Outils -----------------------------------------------------------------------------------

    private fun org.jetbrains.exposed.v1.jdbc.JdbcTransaction.insertVerifyToken(accountId: AccountId, token: String, now: Instant) {
        val expiresAt = now.plus(EmailLinkValidity.ADDRESS_VERIFICATION.toJavaDuration())
        insertEmailToken(EmailToken.hash(token), accountId, EmailTokenPurpose.VERIFY_EMAIL, expiresAt, now)
    }

    private fun checkNewPassword(password: String, field: String) {
        when (PasswordPolicy.check(password)) {
            PasswordPolicy.Problem.TOO_SHORT ->
                throw ApiException(ErrorCode.PASSWORD_TOO_SHORT, "Password must be at least ${PasswordPolicy.MIN_LENGTH} characters", field)
            PasswordPolicy.Problem.TOO_LONG -> invalid(field, "Password must be at most ${PasswordPolicy.MAX_LENGTH} characters")
            null -> Unit
        }
    }

    /**
     * Un fuseau IANA de région (`Europe/Paris`) : ni un décalage fixe (`+02:00`, `Etc/GMT+2`), ni une
     * abréviation (`CEST`), ni un ancien nom (`SystemV/…`).
     */
    private fun parseTimezone(value: String): String {
        val region = '/' in value && !value.startsWith("Etc/") && !value.startsWith("SystemV/")
        if (!region || value !in ZoneId.getAvailableZoneIds()) invalid("timezone", "Timezone must be an IANA region, like Europe/Paris")
        return value
    }

    private fun invalid(field: String, message: String): Nothing = throw ApiException(ErrorCode.VALIDATION_FAILED, message, field)

    private fun tokenInvalid() = ApiException(ErrorCode.TOKEN_INVALID, "Link is unknown, expired or already used")

    private fun blocked() = ApiException(ErrorCode.ACCOUNT_BLOCKED, "Account is blocked")

    private fun unauthenticated() = ApiException(ErrorCode.UNAUTHENTICATED, "Not signed in")
}
