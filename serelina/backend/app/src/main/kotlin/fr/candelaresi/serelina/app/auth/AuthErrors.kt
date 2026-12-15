package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.domain.account.PasswordPolicy

// Les erreurs et contrôles partagés par les services de `auth` (inscription, sessions, mot de passe).

internal fun invalid(field: String, message: String): Nothing = throw ApiException(ErrorCode.VALIDATION_FAILED, message, field)

internal fun tokenInvalid() = ApiException(ErrorCode.TOKEN_INVALID, "Link is unknown, expired or already used")

internal fun blocked() = ApiException(ErrorCode.ACCOUNT_BLOCKED, "Account is blocked")

internal fun unauthenticated() = ApiException(ErrorCode.UNAUTHENTICATED, "Not signed in")

/** Un nouveau mot de passe (inscription, changement ; B-104 : réinitialisation) : 12 à 1024 caractères. */
internal fun checkNewPassword(password: String, field: String) {
    when (PasswordPolicy.check(password)) {
        PasswordPolicy.Problem.TOO_SHORT ->
            throw ApiException(ErrorCode.PASSWORD_TOO_SHORT, "Password must be at least ${PasswordPolicy.MIN_LENGTH} characters", field)
        PasswordPolicy.Problem.TOO_LONG -> invalid(field, "Password must be at most ${PasswordPolicy.MAX_LENGTH} characters")
        null -> Unit
    }
}
