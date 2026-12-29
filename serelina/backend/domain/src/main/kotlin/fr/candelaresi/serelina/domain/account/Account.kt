package fr.candelaresi.serelina.domain.account

import fr.candelaresi.serelina.domain.AccountId
import java.time.Instant

/**
 * Un compte et ses règles (le petit objet métier `Account` de docs/v1/audit-ddd.md, B-103).
 *
 * Les règles d'état vivent ici, pas dans le service : confirmé ou non, bloqué, ce qu'une nouvelle
 * inscription sur la même adresse a le droit de changer. Le service charge le compte, appelle ces
 * fonctions, puis enregistre le résultat. Le hachage du mot de passe n'est jamais affiché.
 */
data class Account(
    val id: AccountId,
    val email: EmailAddress,
    val emailVerifiedAt: Instant?,
    val passwordHash: String,
    val displayName: String,
    val language: String,
    val units: String,
    val theme: String?,
    val healthConsentAt: Instant?,
    /** Les textes acceptés à cette date (P-30) ; vide : app d'avant la 0.38.0, ou accord écrit d'une famille de la 0.20. */
    val consentVersion: String?,
    val blockedAt: Instant?,
) {
    val isVerified: Boolean get() = emailVerifiedAt != null
    val isBlocked: Boolean get() = blockedAt != null

    /** Pourquoi ce compte ne peut pas se connecter, une fois le mot de passe vérifié ; `null` s'il le peut. */
    fun signInRefusal(): SignInRefusal? = when {
        isBlocked -> SignInRefusal.BLOCKED
        !isVerified -> SignInRefusal.UNVERIFIED
        else -> null
    }

    /** L'état montré à l'administration (B-114). Le blocage passe d'abord : bloqué, même jamais confirmé. */
    val status: AccountStatus
        get() = when (signInRefusal()) {
            SignInRefusal.BLOCKED -> AccountStatus.BLOCKED
            SignInRefusal.UNVERIFIED -> AccountStatus.UNVERIFIED
            null -> AccountStatus.ACTIVE
        }

    /**
     * Ce que fait une nouvelle inscription sur cette adresse (api.md, `POST /auth/signup`) :
     * un compte confirmé ne change pas (l'adresse reçoit « vous avez déjà un compte ») ; un compte non
     * confirmé prend le nouveau prénom, le nouveau mot de passe et la nouvelle langue (personne ne bloque
     * une adresse en l'inscrivant sans la confirmer), et ses anciens liens sont annulés par le service. Bloqué avant
     * d'être confirmé (B-114) : rien ne change, sinon une nouvelle inscription lèverait le blocage.
     */
    fun signupAgain(passwordHash: String, displayName: String, language: String, consentVersion: String?, now: Instant): SignupAgain =
        when {
            isVerified -> SignupAgain.AlreadyVerified
            isBlocked -> SignupAgain.Blocked
            else -> SignupAgain.Replaced(
                copy(
                    passwordHash = passwordHash,
                    displayName = displayName,
                    language = language,
                    healthConsentAt = now,
                    consentVersion = consentVersion,
                ),
            )
        }

    /** L'adresse est confirmée (le lien de l'e-mail l'a prouvée). Un compte bloqué ne l'est pas. */
    fun verify(now: Instant): Account {
        check(!isBlocked) { "a blocked account cannot be verified" }
        return if (isVerified) this else copy(emailVerifiedAt = now)
    }

    /**
     * Un nouveau mot de passe (déjà haché) choisi depuis le lien « Mot de passe oublié » (B-104). Le lien est arrivé
     * dans la boîte : il prouve aussi l'adresse, qui devient confirmée. Un compte bloqué ne l'est pas.
     */
    fun resetPassword(passwordHash: String, now: Instant): Account = verify(now).copy(passwordHash = passwordHash)

    override fun toString(): String = "Account(id=$id)"

    companion object {
        /** Un compte tout juste inscrit : pas encore confirmé, consentement santé donné maintenant. */
        fun signup(
            email: EmailAddress,
            passwordHash: String,
            displayName: String,
            language: String,
            consentVersion: String?,
            now: Instant,
        ) = Account(
            id = AccountId.random(),
            email = email,
            emailVerifiedAt = null,
            passwordHash = passwordHash,
            displayName = displayName,
            language = language,
            units = "metric",
            theme = null,
            healthConsentAt = now,
            consentVersion = consentVersion,
            blockedAt = null,
        )
    }
}

enum class SignInRefusal { UNVERIFIED, BLOCKED }

enum class AccountStatus(val code: String) {
    ACTIVE("active"),
    UNVERIFIED("unverified"),
    BLOCKED("blocked"),
}

sealed interface SignupAgain {
    data object AlreadyVerified : SignupAgain
    data object Blocked : SignupAgain
    data class Replaced(val account: Account) : SignupAgain
}
