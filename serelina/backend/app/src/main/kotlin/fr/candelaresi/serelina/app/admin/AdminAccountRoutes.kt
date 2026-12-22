package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.AdminAccountActionRequest
import fr.candelaresi.serelina.contract.AdminAccountResponse
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.SearchAccountRequest
import fr.candelaresi.serelina.contract.UnblockAccountRequest
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.post
import io.ktor.utils.io.ExperimentalKtorApi

/** Les comptes vus par l'administration (B-114, H10.19) : retrouver, bloquer, débloquer, supprimer. */
@OptIn(ExperimentalKtorApi::class)
fun Route.adminAccountRoutes(access: AdminAccess, accounts: AdminAccountService) {
    // POST et non GET : l'adresse e-mail reste dans le corps, hors des journaux de Cloudflare et de l'historique.
    post(ApiPaths.ADMIN_ACCOUNTS_SEARCH) {
        access.admin(call)
        val request = call.receive<SearchAccountRequest>()
        call.respond(blocking { accounts.search(request) })
    }.describe {
        summary = "Find an account by its exact e-mail address"
        description = "Administrators. There is no list of accounts. Changes nothing: a POST so that the address stays out of URLs."
        tag("admin")
        requiresClientHeader()
        requestBody { schema = jsonSchema<SearchAccountRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "The account"
                schema = jsonSchema<AdminAccountResponse>()
            }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.NOT_FOUND,
            )
        }
    }

    post(ApiPaths.ADMIN_ACCOUNT_BLOCK) {
        val admin = access.admin(call)
        val request = call.receive<AdminAccountActionRequest>()
        blocking { accounts.block(admin.accountId, call.parameters["accountId"], request) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Block an account"
        description = "Administrators, confirmed with their own password. Ends the sessions of the account and cancels its pending invitations; its data stays. Reason: abus, demande_rgpd or autre."
        tag("admin")
        requiresClientHeader()
        requestBody { schema = jsonSchema<AdminAccountActionRequest>() }
        responses {
            HttpStatusCode.NoContent { description = "Done" }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.ADMIN_PASSWORD_WRONG,
                ErrorCode.TOO_MANY_ATTEMPTS,
                ErrorCode.NOT_FOUND,
                ErrorCode.ADMIN_ACCOUNT_PROTECTED,
            )
        }
    }

    post(ApiPaths.ADMIN_ACCOUNT_UNBLOCK) {
        val admin = access.admin(call)
        val request = call.receive<UnblockAccountRequest>()
        blocking { accounts.unblock(admin.accountId, call.parameters["accountId"], request) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Unblock an account"
        description = "Administrators, confirmed with their own password. No reason."
        tag("admin")
        requiresClientHeader()
        requestBody { schema = jsonSchema<UnblockAccountRequest>() }
        responses {
            HttpStatusCode.NoContent { description = "Done" }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.ADMIN_PASSWORD_WRONG,
                ErrorCode.TOO_MANY_ATTEMPTS,
                ErrorCode.NOT_FOUND,
            )
        }
    }

    post(ApiPaths.ADMIN_ACCOUNT_DELETE) {
        val admin = access.admin(call)
        val request = call.receive<AdminAccountActionRequest>()
        blocking { accounts.delete(admin.accountId, call.parameters["accountId"], request) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Delete an account"
        description = "Administrators, confirmed with their own password. Immediate and permanent, same rules as POST /me/delete. Reason: abus, demande_rgpd or autre."
        tag("admin")
        requiresClientHeader()
        requestBody { schema = jsonSchema<AdminAccountActionRequest>() }
        responses {
            HttpStatusCode.NoContent { description = "Done" }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.ADMIN_PASSWORD_WRONG,
                ErrorCode.TOO_MANY_ATTEMPTS,
                ErrorCode.NOT_FOUND,
                ErrorCode.ADMIN_ACCOUNT_PROTECTED,
            )
        }
    }
}
