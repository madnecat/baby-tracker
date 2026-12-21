package fr.candelaresi.serelina.app.export

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.HouseholdExport
import io.ktor.http.ContentDisposition
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.response.header
import io.ktor.server.response.respondOutputStream
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.utils.io.ExperimentalKtorApi

/** L'export du foyer (B-113). Mince : lire la requête, appeler le service, répondre le fichier. */
@OptIn(ExperimentalKtorApi::class)
fun Route.exportRoutes(sessions: SessionService, exports: ExportService) {
    get(ApiPaths.HOUSEHOLD_EXPORT) {
        val session = call.session(sessions)
        val file = blocking { exports.export(session.accountId, call.parameters["householdId"], call.request.queryParameters["format"]) }
        call.response.header(
            HttpHeaders.ContentDisposition,
            ContentDisposition.Attachment.withParameter(ContentDisposition.Parameters.FileName, file.name).toString(),
        )
        call.respondOutputStream(file.format.contentType) { file.writeTo(this) }
    }.describe {
        summary = "Export the household"
        description = "Parents only. Everything the household entered, hidden features included, as a file to download. " +
            "json: one document. csv: a ZIP with one table per subject (separator and decimal mark follow the account language). " +
            "10 exports per account in 15 minutes."
        tag("household")
        parameters {
            query("format") { description = "csv or json"; required = true }
        }
        responses {
            HttpStatusCode.OK {
                description = "The file (application/json, or application/zip for csv)"
                schema = jsonSchema<HouseholdExport>()
            }
            errors(
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.NOT_FOUND,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }
}
