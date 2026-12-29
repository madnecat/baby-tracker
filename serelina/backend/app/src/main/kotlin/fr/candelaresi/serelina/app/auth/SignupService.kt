package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.auth.EmailLinks.consumeLink
import fr.candelaresi.serelina.app.auth.EmailLinks.issueLink
import fr.candelaresi.serelina.app.auth.EmailLinks.peekLink
import fr.candelaresi.serelina.app.household.InvitationLinks
import fr.candelaresi.serelina.app.household.Joining.settleVerifiedAccount
import fr.candelaresi.serelina.app.household.logJoined
import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.app.logging.withAccount
import fr.candelaresi.serelina.app.mail.EmailLanguage
import fr.candelaresi.serelina.app.mail.EmailToken
import fr.candelaresi.serelina.app.mail.TransactionalEmails
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.ResendVerificationRequest
import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.account.AccountRules
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.domain.account.SignInRefusal
import fr.candelaresi.serelina.domain.account.SignupAgain
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.EmailTokenPurpose
import fr.candelaresi.serelina.persistence.account.deleteAbandonedAccounts
import fr.candelaresi.serelina.persistence.account.deleteExpiredEmailTokens
import fr.candelaresi.serelina.persistence.account.findAccount
import fr.candelaresi.serelina.persistence.account.findAccountByEmail
import fr.candelaresi.serelina.persistence.account.insertAccount
import fr.candelaresi.serelina.persistence.account.lockAccount
import fr.candelaresi.serelina.persistence.account.lockAccountByEmail
import fr.candelaresi.serelina.persistence.account.pendingInvitation
import fr.candelaresi.serelina.persistence.account.saveAccount
import fr.candelaresi.serelina.persistence.account.setPendingInvitation
import java.time.Clock
import java.time.Instant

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
     * - un compte **bloqué avant d'être confirmé** (B-114) : rien ne change, aucun e-mail ;
     * - un compte **confirmé** : rien ne change, et l'adresse reçoit « vous avez déjà un compte ».
     * Le mot de passe est haché dans tous les cas : le temps de réponse ne dit rien du compte.
     * Le foyer n'est créé qu'à la confirmation ([verifyEmail]) ; avec `invitationToken` (B-105), c'est
     * là aussi que le compte rejoint le foyer qui l'invite.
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
        val version = request.consentVersion
        if (version != null && !AccountRules.isConsentVersion(version)) invalid("consentVersion", "Consent version must be a date, like 2027-01-01")
        // L'invitation éventuelle (B-105) : seulement son hachage, utilisé à la confirmation de l'adresse.
        val invitationHash = request.invitationToken?.let {
            InvitationLinks.hashOf(it) ?: invalid("invitationToken", "Invitation token is not valid")
        }
        // Un e-mail de confirmation par minute et par adresse, que le compte existe ou non ; 20 par heure par IP.
        limiter.take(AttemptLimit.EMAILS_PER_IP, clientIp)
        limiter.take(AttemptLimit.VERIFICATION_EMAIL_PER_ADDRESS, email.key())

        val passwordHash = hasher.hash(request.password)
        val token = EmailToken.generate()
        val now = Instant.now(clock)
        val outcome: SignupOutcome = database.central {
            deleteAbandonedAccounts(now)
            deleteExpiredEmailTokens(now)
            // Verrouillé : une confirmation en cours se termine d'abord, et un compte confirmé ne change plus ici.
            val existing = lockAccountByEmail(email)
            if (existing == null) {
                val account = Account.signup(email, passwordHash, displayName, request.language, request.consentVersion, now)
                insertAccount(account, now)
                setPendingInvitation(account.id, invitationHash)
                issueLink(account.id, EmailTokenPurpose.VERIFY_EMAIL, token, now)
                return@central SignupOutcome.Created(account)
            }
            when (val again = existing.signupAgain(passwordHash, displayName, request.language, request.consentVersion, now)) {
                is SignupAgain.Replaced -> {
                    saveAccount(again.account, now)
                    // L'invitation notée ne reste que si cette inscription porte la même. Sinon la personne reçoit son propre
                    // foyer, et accepte son invitation une fois connectée (docs/v1/api.md).
                    if (pendingInvitation(existing.id) != invitationHash) setPendingInvitation(existing.id, null)
                    issueLink(existing.id, EmailTokenPurpose.VERIFY_EMAIL, token, now)
                    SignupOutcome.Replaced(again.account)
                }
                SignupAgain.AlreadyVerified -> SignupOutcome.AlreadyVerified(existing)
                SignupAgain.Blocked -> SignupOutcome.Blocked
            }
        }
        when (outcome) {
            is SignupOutcome.Created -> {
                withAccount(outcome.account.id) { AppLog.info(LogEvent.ACCOUNT_CREATED) }
                sendVerification(outcome.account, token)
            }
            is SignupOutcome.Replaced -> sendVerification(outcome.account, token)
            SignupOutcome.Blocked -> Unit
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
        data object Blocked : SignupOutcome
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
            // Avant de chercher le compte : le même travail, que l'adresse en ait un ou non.
            deleteExpiredEmailTokens(now)
            val account = findAccountByEmail(email)?.takeIf { it.signInRefusal() == SignInRefusal.UNVERIFIED } ?: return@central null
            issueLink(account.id, EmailTokenPurpose.VERIFY_EMAIL, token, now)
            account
        } ?: return
        sendVerification(account, token)
    }

    /**
     * `POST /auth/verify-email` : le lien de l'e-mail. Confirme l'adresse, fait rejoindre le foyer de
     * l'invitation notée à l'inscription si elle est encore valable (B-105), sinon crée le foyer du parent
     * (avec le fuseau envoyé par l'app), et ouvre une session : le lien ouvre directement l'app (H7.2 bis).
     * Un lien inconnu, déjà utilisé ou expiré : `TOKEN_INVALID`.
     *
     * Le lien prouve la boîte, le mot de passe prouve l'inscription : il faut les deux ([checkSignupPassword]).
     */
    fun verifyEmail(request: VerifyEmailRequest, clientIp: String): OpenedSession {
        val timezone = HouseholdTimezone.parse(request.timezone)
            ?: invalid("timezone", "Timezone must be an IANA region, like Europe/Paris")
        val now = Instant.now(clock)
        checkSignupPassword(request, clientIp, now)
        // Une nouvelle inscription entre-temps annule le lien : il ne sert qu'avec le mot de passe qu'on vient de vérifier.
        val (accountId, joined) = database.central {
            val id = consumeLink(request.token, EmailTokenPurpose.VERIFY_EMAIL, now) ?: return@central null
            val account = lockAccount(id) ?: return@central null
            if (account.signInRefusal() == SignInRefusal.BLOCKED) throw blocked()
            saveAccount(account.verify(now), now)
            id to settleVerifiedAccount(account, timezone, now, useInvitation = true)
        } ?: throw tokenInvalid()
        withAccount(accountId) {
            AppLog.info(LogEvent.ACCOUNT_VERIFIED)
            joined?.let(::logJoined)
        }
        return sessions.open(accountId)
    }

    /**
     * La personne qui ouvre le lien est bien celle qui s'est inscrite (P-16). Un mot de passe absent ou faux n'utilise pas
     * le lien ; faux, il compte comme une connexion ratée.
     */
    private fun checkSignupPassword(request: VerifyEmailRequest, clientIp: String, now: Instant) {
        val account = database.central { peekLink(request.token, EmailTokenPurpose.VERIFY_EMAIL, now)?.let { findAccount(it) } }
            ?: throw tokenInvalid()
        if (account.isBlocked) throw blocked()
        if (request.password.isEmpty()) invalid("password", "The password chosen at signup is required")
        val attempt = limiter.take(AttemptLimit.LOGIN_PER_IP, clientIp)
        if (!hasher.matches(request.password, account.passwordHash)) {
            AppLog.info(LogEvent.AUTH_LOGIN_FAILED, LogField.REASON to "bad_password")
            throw ApiException(ErrorCode.INVALID_CREDENTIALS, "Password is wrong")
        }
        limiter.forgive(attempt)
    }
}
