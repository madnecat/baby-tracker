package fr.candelaresi.serelina.app.account

import fr.candelaresi.serelina.app.auth.MeService
import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.clearSessionCookie
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.DeleteAccountRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.UpdateMeRequest
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.utils.io.ExperimentalKtorApi

/** Les réglages du compte (B-113) : les changer, supprimer le compte. Lire le compte et le mot de passe : `MeRoutes`. */
@OptIn(ExperimentalKtorApi::class)
fun Route.accountSettingsRoutes(sessions: SessionService, profiles: ProfileService, deletions: AccountDeletionService, me: MeService) {
    patch(ApiPaths.ME) {
        val session = call.session(sessions)
        val request = call.receive<UpdateMeRequest>()
        call.respond(
            blocking {
                profiles.update(session.accountId, request)
                me.of(session.accountId)
            },
        )
    }.describe {
        summary = "Change my settings"
        description = "Signed in. Display name, language (fr, en), units (metric, imperial), theme (light, dark, auto). " +
            "Only the fields sent change. The parent's own sheet follows the display name."
        tag("account")
        requiresClientHeader()
        requestBody { schema = jsonSchema<UpdateMeRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "The account"
                schema = jsonSchema<MeResponse>()
            }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.VALIDATION_FAILED)
        }
    }

    post(ApiPaths.ME_DELETE) {
        val session = call.session(sessions)
        val request = call.receive<DeleteAccountRequest>()
        blocking { deletions.deleteOwn(session.accountId, request) }
        call.clearSessionCookie()
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Delete my account"
        description = "Signed in, confirmed with the password. Immediate and permanent. The last parent takes the whole household " +
            "with them; otherwise the household stays, without the parent's own sheet. " +
            "5 wrong passwords per account in 15 minutes, then TOO_MANY_ATTEMPTS."
        tag("account")
        requiresClientHeader()
        requestBody { schema = jsonSchema<DeleteAccountRequest>() }
        responses {
            HttpStatusCode.NoContent { description = "Account deleted" }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.CURRENT_PASSWORD_WRONG,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }
}
