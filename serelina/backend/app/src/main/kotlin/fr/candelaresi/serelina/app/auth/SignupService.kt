package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.app.mail.EmailLanguage
import fr.candelaresi.serelina.app.mail.EmailToken
import fr.candelaresi.serelina.app.mail.TransactionalEmails
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.ResendVerificationRequest
import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.account.AccountRules
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.domain.account.EmailLinkValidity
import fr.candelaresi.serelina.domain.account.SignInRefusal
import fr.candelaresi.serelina.domain.account.SignupAgain
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.Database.Companion.declare
import fr.candelaresi.serelina.persistence.account.EmailTokenPurpose
import fr.candelaresi.serelina.persistence.account.consumeEmailToken
import fr.candelaresi.serelina.persistence.account.createHouseholdForParent
import fr.candelaresi.serelina.persistence.account.deleteAbandonedAccounts
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.account.findAccountByEmail
import fr.candelaresi.serelina.persistence.account.findMembership
import fr.candelaresi.serelina.persistence.account.insertAccount
import fr.candelaresi.serelina.persistence.account.insertEmailToken
import fr.candelaresi.serelina.persistence.account.revokeEmailTokens
import fr.candelaresi.serelina.persistence.account.saveAccount
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.time.toJavaDuration

/**
 * Inscription et confirmation de l'adresse (B-103 ; docs/v1/api.md, « Compte et connexion »).
 * Le lien de confirmation crée le foyer du parent et ouvre une session ([SessionService]).
 *
 * Toutes ces fonctions bloquent (base, Argon2id) : les routes les appellent hors du fil de Ktor.
 */
class SignupService(
    private val database: Database,
    private val emails: TransactionalEmails,
    private val hasher: PasswordHasher,
    private val limiter: AttemptLimiter,
    private val sessions: SessionService,
    private val clock: Clock,
) {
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
     * Un lien inconnu, déjà utilisé ou expiré : `TOKEN_INVALID`.
     */
    fun verifyEmail(request: VerifyEmailRequest): OpenedSession {
        val timezone = parseTimezone(request.timezone)
        if (!EmailToken.isWellFormed(request.token)) throw tokenInvalid()
        val now = Instant.now(clock)
        val accountId = database.central {
            val id = consumeEmailToken(EmailToken.hash(request.token), EmailTokenPurpose.VERIFY_EMAIL, now)
                ?: return@central null
            val account = findAccount(id) ?: return@central null
            if (account.signInRefusal() == SignInRefusal.BLOCKED) throw blocked()
            saveAccount(account.verify(now), now)
            // Le foyer du parent, s'il n'en a pas encore (B-105 ajoutera l'invitation).
            declare(Database.ACCOUNT_SETTING, id.value.toString())
            if (findMembership(id) == null) createHouseholdForParent(id, account.displayName, timezone, now)
            id
        } ?: throw tokenInvalid()
        withAccount(accountId) { AppLog.info(LogEvent.ACCOUNT_VERIFIED) }
        return sessions.open(accountId)
    }

    private fun JdbcTransaction.insertVerifyToken(accountId: AccountId, token: String, now: Instant) {
        val expiresAt = now.plus(EmailLinkValidity.ADDRESS_VERIFICATION.toJavaDuration())
        insertEmailToken(EmailToken.hash(token), accountId, EmailTokenPurpose.VERIFY_EMAIL, expiresAt, now)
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
}
