package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.contract.AdminActionsResponse
import fr.candelaresi.serelina.contract.AdminHouseholdsResponse
import fr.candelaresi.serelina.contract.AdminOverviewResponse
import fr.candelaresi.serelina.contract.AdminServerResponse
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.utils.io.ExperimentalKtorApi

/** Ce que l'administration lit (B-114) : chiffres, état du serveur, journal des actions. Rien ne change ici. */
@OptIn(ExperimentalKtorApi::class)
fun Route.adminStatsRoutes(access: AdminAccess, stats: AdminStatsService) {
    get(ApiPaths.ADMIN_OVERVIEW) {
        access.admin(call)
        call.respond(blocking { stats.overview() })
    }.describe {
        summary = "Figures of the whole service"
        description = "Administrators. Counts only: households (new this month, active in the last 7 days), verified accounts, caregivers, database size."
        tag("admin")
        responses {
            HttpStatusCode.OK {
                description = "The figures"
                schema = jsonSchema<AdminOverviewResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE)
        }
    }

    get(ApiPaths.ADMIN_HOUSEHOLDS) {
        access.admin(call)
        call.respond(blocking { stats.households() })
    }.describe {
        summary = "Every household, as figures"
        description = "Administrators. One line per household, most recently active first: members, children, entries, last activity. Never a name or health data."
        tag("admin")
        responses {
            HttpStatusCode.OK {
                description = "The households"
                schema = jsonSchema<AdminHouseholdsResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE)
        }
    }

    get(ApiPaths.ADMIN_SERVER) {
        access.admin(call)
        call.respond(blocking { stats.server() })
    }.describe {
        summary = "State of the server"
        description = "Administrators, read only: version, last backup (and last successful one), accounts waiting for e-mail verification."
        tag("admin")
        responses {
            HttpStatusCode.OK {
                description = "The state"
                schema = jsonSchema<AdminServerResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE)
        }
    }

    get(ApiPaths.ADMIN_ACTIONS) {
        access.admin(call)
        call.respond(blocking { stats.actions() })
    }.describe {
        summary = "Journal of the actions on accounts"
        description = "Administrators. The last 200 blocks, unblocks and deletions, newest first."
        tag("admin")
        responses {
            HttpStatusCode.OK {
                description = "The actions"
                schema = jsonSchema<AdminActionsResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE)
        }
    }
}
