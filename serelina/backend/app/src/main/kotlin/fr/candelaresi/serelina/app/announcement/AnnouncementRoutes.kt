package fr.candelaresi.serelina.app.announcement

import fr.candelaresi.serelina.app.admin.AdminAccess
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.AdminAnnouncementResponse
import fr.candelaresi.serelina.contract.AnnouncementResponse
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.PublishAnnouncementRequest
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.put
import io.ktor.utils.io.ExperimentalKtorApi

/** L'annonce (B-114, H10.18) : lue sans connexion (H7.1), publiée ou retirée par un administrateur. */
@OptIn(ExperimentalKtorApi::class)
fun Route.announcementRoutes(access: AdminAccess, announcements: AnnouncementService) {
    get(ApiPaths.ANNOUNCEMENT) {
        val language = call.request.queryParameters["language"]
        call.respond(blocking { announcements.current(language) })
    }.describe {
        summary = "The current announcement"
        description = "Public, without session. Empty when there is none. The text is plain text, in the language asked for, or in the other one if missing."
        tag("system")
        parameters { query("language") { description = "fr or en (default: en)" } }
        responses {
            HttpStatusCode.OK {
                description = "The announcement, if any"
                schema = jsonSchema<AnnouncementResponse>()
            }
            errors(ErrorCode.VALIDATION_FAILED)
        }
    }

    get(ApiPaths.ADMIN_ANNOUNCEMENT) {
        access.admin(call)
        call.respond(blocking { announcements.published() })
    }.describe {
        summary = "The published announcement, in every language"
        description = "Administrators. Also when it has not started yet or has ended."
        tag("admin")
        responses {
            HttpStatusCode.OK {
                description = "The announcement, if any"
                schema = jsonSchema<AdminAnnouncementResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE)
        }
    }

    put(ApiPaths.ADMIN_ANNOUNCEMENT) {
        val admin = access.admin(call)
        val request = call.receive<PublishAnnouncementRequest>()
        call.respond(blocking { announcements.publish(admin.accountId, request) })
    }.describe {
        summary = "Publish the announcement"
        description = "Administrators. Replaces the previous one. A text for fr, en or both (500 characters), start (default: now), end (optional)."
        tag("admin")
        requiresClientHeader()
        requestBody { schema = jsonSchema<PublishAnnouncementRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "The announcement"
                schema = jsonSchema<AdminAnnouncementResponse>()
            }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.VALIDATION_FAILED)
        }
    }

    delete(ApiPaths.ADMIN_ANNOUNCEMENT) {
        val admin = access.admin(call)
        blocking { announcements.withdraw(admin.accountId) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Withdraw the announcement"
        description = "Administrators. Also fine when there is none."
        tag("admin")
        requiresClientHeader()
        responses {
            HttpStatusCode.NoContent { description = "Withdrawn" }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE)
        }
    }
}
