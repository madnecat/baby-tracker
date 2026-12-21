package fr.candelaresi.serelina.app.growth

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.Operation
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.utils.io.ExperimentalKtorApi

/**
 * Les routes de la croissance (B-109 ; docs/v1/api.md, « Tendances et croissance »). Minces, comme un
 * contrôleur ASP.NET : lire la requête, appeler le service, répondre. Parents seulement.
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.growthRoutes(sessions: SessionService, growth: GrowthService) {
    get(ApiPaths.HOUSEHOLD_PERSON_GROWTH) {
        val session = call.session(sessions)
        call.respond(blocking { growth.read(session.accountId, call.parameters["householdId"], call.parameters["personId"]) })
    }.describe {
        summary = "Growth measurements and WHO curves of a child"
        description = "Parents only. Measurements (oldest first) and the WHO percentile curves (3, 15, 50, 85, 97) from birth " +
            "to the child's age plus one month, in grams and millimetres. No curves while the reference is unknown (sex " +
            "unspecified and no growthReference): the app asks for it once (H4.7). Never a percentile of a measurement."
        tag("growth")
        responses {
            HttpStatusCode.OK {
                description = "The growth of the child"
                schema = jsonSchema<GrowthResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }

    post(ApiPaths.HOUSEHOLD_PERSON_GROWTH) {
        val session = call.session(sessions)
        val request = call.receive<GrowthMeasurementRequest>()
        val saved = blocking { growth.create(session.accountId, call.parameters["householdId"], call.parameters["personId"], request) }
        call.respond(HttpStatusCode.Created, saved)
    }.describe {
        summary = "Add a growth measurement"
        description = "Parents only. measuredOn (between birth and today), and at least one of weightG, lengthMm, " +
            "headCircumferenceMm. FEATURE_DISABLED when Growth is turned off for this child."
        tag("growth")
        requiresClientHeader()
        requestBody { schema = jsonSchema<GrowthMeasurementRequest>() }
        measurementResponse(HttpStatusCode.Created, "The new measurement", ErrorCode.FEATURE_DISABLED)
    }

    put(ApiPaths.HOUSEHOLD_PERSON_GROWTH_MEASUREMENT) {
        val session = call.session(sessions)
        val request = call.receive<GrowthMeasurementRequest>()
        call.respond(
            blocking {
                growth.replace(
                    session.accountId,
                    call.parameters["householdId"],
                    call.parameters["personId"],
                    call.parameters["measurementId"],
                    request,
                )
            },
        )
    }.describe {
        summary = "Correct a growth measurement"
        description = "Parents only. The whole form replaces the measurement (fields left out are cleared)."
        tag("growth")
        requiresClientHeader()
        requestBody { schema = jsonSchema<GrowthMeasurementRequest>() }
        measurementResponse(HttpStatusCode.OK, "The measurement")
    }

    delete(ApiPaths.HOUSEHOLD_PERSON_GROWTH_MEASUREMENT) {
        val session = call.session(sessions)
        blocking {
            growth.delete(session.accountId, call.parameters["householdId"], call.parameters["personId"], call.parameters["measurementId"])
        }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Delete a growth measurement"
        description = "Parents only. Deleted for good."
        tag("growth")
        requiresClientHeader()
        responses {
            HttpStatusCode.NoContent { description = "Measurement deleted" }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }
}

@OptIn(ExperimentalKtorApi::class)
private fun Operation.Builder.measurementResponse(status: HttpStatusCode, text: String, vararg extra: ErrorCode) {
    responses {
        status {
            description = text
            schema = jsonSchema<GrowthMeasurementResponse>()
        }
        errors(
            ErrorCode.CLIENT_HEADER_MISSING,
            ErrorCode.UNAUTHENTICATED,
            ErrorCode.ACCOUNT_BLOCKED,
            ErrorCode.VALIDATION_FAILED,
            ErrorCode.FORBIDDEN_ROLE,
            ErrorCode.NOT_FOUND,
            *extra,
        )
    }
}
