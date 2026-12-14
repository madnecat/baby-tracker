package fr.candelaresi.serelina.app.http

import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.VersionResponse
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.utils.io.ExperimentalKtorApi
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit

/** `GET /v1/version` : sans connexion, pour vérifier qu'un client parle bien au backend (plan.md). */
@OptIn(ExperimentalKtorApi::class)
fun Route.versionRoutes(version: String, clock: Clock) {
    get(ApiPaths.VERSION) {
        val now = Instant.now(clock).truncatedTo(ChronoUnit.SECONDS)
        call.respond(VersionResponse(version = version, serverNow = now.toString()))
    }.describe {
        summary = "Version of the backend"
        description = "Public, without session. Returns the backend version and the server time, which clients use for timers."
        tag("system")
        responses {
            HttpStatusCode.OK {
                description = "The version"
                schema = jsonSchema<VersionResponse>()
            }
        }
    }
}
