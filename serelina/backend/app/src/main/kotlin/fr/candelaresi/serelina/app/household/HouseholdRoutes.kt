package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ChangeRoleRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.patch
import io.ktor.utils.io.ExperimentalKtorApi

/**
 * Les routes « Foyer » et « Membres » (B-105 ; docs/v1/api.md). Comme un contrôleur ASP.NET mince :
 * lire la requête, appeler le service, répondre. Toutes pour les parents seulement (P).
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.householdRoutes(sessions: SessionService, households: HouseholdService, members: MemberService) {
    get(ApiPaths.HOUSEHOLD) {
        val session = call.session(sessions)
        call.respond(blocking { households.view(session.accountId, call.parameters["householdId"]) })
    }.describe {
        summary = "My household"
        description = "Parents only. Timezone, night range, persons, members (with their number of entries) and pending invitations."
        tag("household")
        responses {
            HttpStatusCode.OK {
                description = "The household"
                schema = jsonSchema<HouseholdResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }

    patch(ApiPaths.HOUSEHOLD) {
        val session = call.session(sessions)
        val request = call.receive<UpdateHouseholdRequest>()
        call.respond(blocking { households.update(session.accountId, call.parameters["householdId"], request) })
    }.describe {
        summary = "Change the household settings"
        description = "Parents only. Timezone (IANA region) and night range (HH:MM, every 30 minutes, start and end differ). " +
            "Only the fields sent change; they apply to past entries too."
        tag("household")
        requiresClientHeader()
        requestBody { schema = jsonSchema<UpdateHouseholdRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "The household"
                schema = jsonSchema<HouseholdResponse>()
            }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.NOT_FOUND,
            )
        }
    }

    patch(ApiPaths.HOUSEHOLD_MEMBER) {
        val session = call.session(sessions)
        val request = call.receive<ChangeRoleRequest>()
        blocking { members.changeRole(session.accountId, call.parameters["householdId"], call.parameters["accountId"], request) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Change a member's role"
        description = "Parents only. parent or caregiver. Refused if the household would have no parent left (LAST_PARENT)."
        tag("household")
        requiresClientHeader()
        requestBody { schema = jsonSchema<ChangeRoleRequest>() }
        responses {
            HttpStatusCode.NoContent { description = "Role changed" }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.NOT_FOUND,
                ErrorCode.LAST_PARENT,
            )
        }
    }

    delete(ApiPaths.HOUSEHOLD_MEMBER) {
        val session = call.session(sessions)
        blocking { members.remove(session.accountId, call.parameters["householdId"], call.parameters["accountId"]) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Remove a member"
        description = "Parents only. Their entries stay. They get a new, empty household of their own. " +
            "Refused for the last parent (LAST_PARENT)."
        tag("household")
        requiresClientHeader()
        responses {
            HttpStatusCode.NoContent { description = "Member removed" }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.NOT_FOUND,
                ErrorCode.LAST_PARENT,
            )
        }
    }
}
