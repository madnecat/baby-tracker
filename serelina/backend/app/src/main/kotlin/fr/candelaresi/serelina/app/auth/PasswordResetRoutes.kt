package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.PasswordResetConfirmRequest
import fr.candelaresi.serelina.contract.PasswordResetInspectRequest
import fr.candelaresi.serelina.contract.PasswordResetInspectResponse
import fr.candelaresi.serelina.contract.PasswordResetRequest
import fr.candelaresi.serelina.contract.SessionResponse
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.post
import io.ktor.utils.io.ExperimentalKtorApi

/**
 * Les routes « Mot de passe oublié » (B-104 ; docs/v1/api.md). Le travail est dans [PasswordResetService] ;
 * ici, seulement HTTP. Le jeton passe toujours dans le corps, jamais dans l'adresse.
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.passwordResetRoutes(reset: PasswordResetService, me: MeService, clientAddress: ClientAddress) {
    post(ApiPaths.AUTH_PASSWORD_RESET) {
        val request = call.receive<PasswordResetRequest>()
        val ip = clientAddress.of(call)
        blocking { reset.request(request, ip) }
        call.respond(HttpStatusCode.Accepted)
    }.describe {
        summary = "Ask for a password reset link"
        description = "Public. Always answers 202, whether the address has an account or not. " +
            "Sends the reset e-mail (link valid 1 h, single use) to an existing account. At most once a minute per address."
        tag("auth")
        requiresClientHeader()
        requestBody { schema = jsonSchema<PasswordResetRequest>() }
        responses {
            HttpStatusCode.Accepted { description = "Accepted: check your mailbox" }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.VALIDATION_FAILED, ErrorCode.TOO_MANY_ATTEMPTS)
        }
    }

    post(ApiPaths.AUTH_PASSWORD_RESET_INSPECT) {
        val request = call.receive<PasswordResetInspectRequest>()
        val ip = clientAddress.of(call)
        call.respond(blocking { reset.inspect(request, ip) })
    }.describe {
        summary = "Check a password reset link"
        description = "Public. Answers the account's e-mail address without using the link. " +
            "20 unknown, expired or used links per IP address in 15 minutes, then TOO_MANY_ATTEMPTS."
        tag("auth")
        requiresClientHeader()
        requestBody { schema = jsonSchema<PasswordResetInspectRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "The link is valid"
                schema = jsonSchema<PasswordResetInspectResponse>()
            }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.TOKEN_INVALID, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.TOO_MANY_ATTEMPTS)
        }
    }

    post(ApiPaths.AUTH_PASSWORD_RESET_CONFIRM) {
        val request = call.receive<PasswordResetConfirmRequest>()
        val ip = clientAddress.of(call)
        val session = blocking { reset.confirm(request, ip) }
        call.respondSession(session, me)
    }.describe {
        summary = "Choose a new password"
        description = "Public. Uses the link, sets the new password (12 to 1024 characters), verifies the address " +
            "(creating the household with the given timezone if needed), ends every session of the account, " +
            "and opens a new one (like login)."
        tag("auth")
        requiresClientHeader()
        requestBody { schema = jsonSchema<PasswordResetConfirmRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "Signed in. The token is in the body only for apps (X-Client header)."
                schema = jsonSchema<SessionResponse>()
            }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.PASSWORD_TOO_SHORT,
                ErrorCode.TOKEN_INVALID,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }
}
