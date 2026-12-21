package fr.candelaresi.serelina.app.trends

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.TrendsResponse
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.utils.io.ExperimentalKtorApi

/** La route des Tendances (B-112). Mince : lire la requête, appeler le service, répondre. */
@OptIn(ExperimentalKtorApi::class)
fun Route.trendsRoutes(sessions: SessionService, trends: TrendsService) {
    get(ApiPaths.HOUSEHOLD_PERSON_TRENDS) {
        val session = call.session(sessions)
        val q = call.request.queryParameters
        call.respond(blocking { trends.read(session.accountId, call.parameters["householdId"], call.parameters["personId"], q["period"], q["chart"]) })
    }.describe {
        summary = "Trends of a person over a rolling period"
        description = "Parents only. Rolling periods in calendar days of the household time zone (7d = the 6 previous days and " +
            "today, in progress). Without chart: the charts this account shows (or the defaults), only for enabled features. " +
            "With chart: that chart alone and its three figures. Averages per day over finished days since the first entry. " +
            "No norm, no verdict. temperature: the last 48 hours with medication doses."
        tag("trends")
        parameters {
            query("period") { description = "7d (default), 30d or 3m" }
            query("chart") { description = "sleep, feeds, diapers, night_and_naps, bottle_volumes, wake_windows, breast_sides, temperature, tummy_time" }
        }
        responses {
            HttpStatusCode.OK {
                description = "The charts"
                schema = jsonSchema<TrendsResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.VALIDATION_FAILED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }
}
