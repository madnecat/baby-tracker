package fr.candelaresi.serelina.app.today

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.TodayResponse
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.utils.io.ExperimentalKtorApi

/** La route d'Aujourd'hui (B-112). Mince, comme un contrôleur ASP.NET : lire la requête, appeler le service, répondre. */
@OptIn(ExperimentalKtorApi::class)
fun Route.todayRoutes(sessions: SessionService, today: TodayService) {
    get(ApiPaths.HOUSEHOLD_PERSON_TODAY) {
        val session = call.session(sessions)
        call.respond(blocking { today.read(session.accountId, call.parameters["householdId"], call.parameters["personId"]) })
    }.describe {
        summary = "The Today screen of a person, in one response"
        description = "Parents and caregivers (children only for a caregiver). The cards to show, already ordered (timers and fever " +
            "first, then by moment of the day: morning, day, night of the household night range, or the account's fixed order), " +
            "each card's values, the night mode and the quick entry values. The next sleep is an estimate (0.20 logic, unchanged)."
        tag("today")
        responses {
            HttpStatusCode.OK {
                description = "The Today screen"
                schema = jsonSchema<TodayResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.NOT_FOUND)
        }
    }
}
