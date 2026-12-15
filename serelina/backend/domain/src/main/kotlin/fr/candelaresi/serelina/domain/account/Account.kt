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
    val blockedAt: Instant?,
    /** Une nouvelle inscription a remplacé le mot de passe avant la confirmation (voir [linkOpensSession]). */
    val signupReplaced: Boolean = false,
) {
    val isVerified: Boolean get() = emailVerifiedAt != null
    val isBlocked: Boolean get() = blockedAt != null

    /** Pourquoi ce compte ne peut pas se connecter, une fois le mot de passe vérifié ; `null` s'il le peut. */
    fun signInRefusal(): SignInRefusal? = when {
        !isVerified -> SignInRefusal.UNVERIFIED
        isBlocked -> SignInRefusal.BLOCKED
        else -> null
    }

    /**
     * Ce que fait une nouvelle inscription sur cette adresse (api.md, `POST /auth/signup`) :
     * un compte confirmé ne change pas (l'adresse reçoit « vous avez déjà un compte ») ; un compte non
     * confirmé prend le nouveau prénom, le nouveau mot de passe et la nouvelle langue (personne ne bloque
     * une adresse en l'inscrivant sans la confirmer), et ses anciens liens sont annulés par le service.
     */
    fun signupAgain(passwordHash: String, displayName: String, language: String, now: Instant): SignupAgain =
        if (isVerified) {
            SignupAgain.AlreadyVerified
        } else {
            SignupAgain.Replaced(
                copy(passwordHash = passwordHash, displayName = displayName, language = language, healthConsentAt = now, signupReplaced = true),
            )
        }

    /**
     * Vrai si le lien de confirmation peut ouvrir la session directement. Faux quand l'adresse a été
     * réinscrite avant d'être confirmée : la personne qui a fait l'une des deux inscriptions connaît le
     * mot de passe, et ce n'est peut-être pas celle qui clique. Elle se connecte alors avec son mot de passe.
     */
    fun linkOpensSession(): Boolean = !signupReplaced

    /** L'adresse est confirmée (le lien de l'e-mail l'a prouvée). Un compte bloqué ne l'est pas. */
    fun verify(now: Instant): Account {
        check(!isBlocked) { "a blocked account cannot be verified" }
        return if (isVerified) this else copy(emailVerifiedAt = now)
    }

    override fun toString(): String = "Account(id=$id)"

    companion object {
        /** Un compte tout juste inscrit : pas encore confirmé, consentement santé donné maintenant. */
        fun signup(email: EmailAddress, passwordHash: String, displayName: String, language: String, now: Instant) = Account(
            id = AccountId.random(),
            email = email,
            emailVerifiedAt = null,
            passwordHash = passwordHash,
            displayName = displayName,
            language = language,
            units = "metric",
            theme = null,
            healthConsentAt = now,
            blockedAt = null,
        )
    }
}

enum class SignInRefusal { UNVERIFIED, BLOCKED }

sealed interface SignupAgain {
    data object AlreadyVerified : SignupAgain
    data class Replaced(val account: Account) : SignupAgain
}
