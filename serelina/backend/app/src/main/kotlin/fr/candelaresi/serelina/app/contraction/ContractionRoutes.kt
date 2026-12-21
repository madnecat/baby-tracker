package fr.candelaresi.serelina.app.contraction

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ContractionsResponse
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.utils.io.ExperimentalKtorApi

/**
 * La route des contractions (B-111 ; docs/v1/api.md, « Journal »). Mince, comme un contrôleur ASP.NET : lire la
 * requête, appeler le service, répondre. Noter une contraction passe par les saisies (`PUT …/events/{eventId}`).
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.contractionRoutes(sessions: SessionService, contractions: ContractionService) {
    get(ApiPaths.HOUSEHOLD_PERSON_CONTRACTIONS) {
        val session = call.session(sessions)
        val series = call.request.queryParameters["series"]
        call.respond(blocking { contractions.read(session.accountId, call.parameters["householdId"], call.parameters["personId"], series) })
    }.describe {
        summary = "Contractions of an adult profile, grouped in series"
        description = "Parents only, an adult profile. A new series starts after 1 hour without a contraction. " +
            "The last hour and the last two hours (count, mean gap start to start, mean duration), the last contraction, every " +
            "series (newest first) and, in detail, the series given by ?series= (the id of one of its contractions) or the " +
            "newest. Facts only: no threshold, no advice. Still readable when the feature is turned off (history after birth). " +
            "Contractions are written as events of type contraction."
        tag("contractions")
        parameters { query("series") { description = "The id of a contraction of the series to open (default: the newest series)" } }
        responses {
            HttpStatusCode.OK {
                description = "The contractions"
                schema = jsonSchema<ContractionsResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.VALIDATION_FAILED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }
}
