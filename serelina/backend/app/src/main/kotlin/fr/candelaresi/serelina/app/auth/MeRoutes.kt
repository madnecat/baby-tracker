package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ChangePasswordRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MeResponse
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.post
import io.ktor.utils.io.ExperimentalKtorApi

/** Les routes « Mon compte » (B-103 ; docs/v1/api.md) : lire le compte, changer le mot de passe. */
@OptIn(ExperimentalKtorApi::class)
fun Route.meRoutes(sessions: SessionService, passwords: PasswordService, me: MeService) {
    get(ApiPaths.ME) {
        val session = call.session(sessions)
        call.respond(blocking { me.of(session.accountId) })
    }.describe {
        summary = "My account"
        description = "Signed in. The account, its household and the persons it may see (children only for a caregiver)."
        tag("account")
        responses {
            HttpStatusCode.OK {
                description = "The account"
                schema = jsonSchema<MeResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED)
        }
    }

    post(ApiPaths.ME_PASSWORD) {
        val session = call.session(sessions)
        val request = call.receive<ChangePasswordRequest>()
        blocking { passwords.changePassword(session, request) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Change my password"
        description = "Signed in. Current password, then the new one. Ends the other sessions; this one stays open. " +
            "5 wrong current passwords per account in 15 minutes, then TOO_MANY_ATTEMPTS."
        tag("account")
        requiresClientHeader()
        requestBody { schema = jsonSchema<ChangePasswordRequest>() }
        responses {
            HttpStatusCode.NoContent { description = "Password changed" }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.PASSWORD_TOO_SHORT,
                ErrorCode.CURRENT_PASSWORD_WRONG,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }
}
