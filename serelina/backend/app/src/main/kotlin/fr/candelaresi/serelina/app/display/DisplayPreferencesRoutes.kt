package fr.candelaresi.serelina.app.display

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.patch
import io.ktor.utils.io.ExperimentalKtorApi

/** Les préférences d'affichage du compte (B-112). Minces : lire la requête, appeler le service, répondre. */
@OptIn(ExperimentalKtorApi::class)
fun Route.displayPreferencesRoutes(sessions: SessionService, preferences: DisplayPreferencesService) {
    get(ApiPaths.HOUSEHOLD_DISPLAY_PREFERENCES) {
        val session = call.session(sessions)
        call.respond(blocking { preferences.read(session.accountId, call.parameters["householdId"]) })
    }.describe {
        summary = "What this account shows"
        description = "Parents and caregivers, each their own: displayed person, Today cards (auto or fixed order, hidden " +
            "cards), Trends charts (absent: the defaults), dismissed one-time suggestions."
        tag("display-preferences")
        responses {
            HttpStatusCode.OK {
                description = "The preferences"
                schema = jsonSchema<DisplayPreferencesBody>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.NOT_FOUND)
        }
    }

    patch(ApiPaths.HOUSEHOLD_DISPLAY_PREFERENCES) {
        val session = call.session(sessions)
        val body = call.receive<PatchDisplayPreferencesRequest>()
        call.respond(blocking { preferences.change(session.accountId, call.parameters["householdId"], body) })
    }.describe {
        summary = "Change what this account shows"
        description = "An absent field does not change; a present one replaces its previous value. Only nightSummary, nextSleep, last24h, lastTimes and upcoming can be ordered or hidden. " +
            "The displayed person must be of this household (a child for a caregiver)."
        tag("display-preferences")
        requiresClientHeader()
        requestBody { schema = jsonSchema<PatchDisplayPreferencesRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "The saved preferences"
                schema = jsonSchema<DisplayPreferencesBody>()
            }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.VALIDATION_FAILED, ErrorCode.NOT_FOUND)
        }
    }
}
