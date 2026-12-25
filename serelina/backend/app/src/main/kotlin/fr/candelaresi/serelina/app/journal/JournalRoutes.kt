package fr.candelaresi.serelina.app.journal

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.JournalDayResponse
import fr.candelaresi.serelina.contract.JournalPeriodResponse
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.utils.io.ExperimentalKtorApi

/** Les routes du Journal (B-112). Minces : lire la requête, appeler le service, répondre. */
@OptIn(ExperimentalKtorApi::class)
fun Route.journalRoutes(sessions: SessionService, journal: JournalService) {
    get(ApiPaths.HOUSEHOLD_PERSON_JOURNAL_DAY) {
        val session = call.session(sessions)
        val q = call.request.queryParameters
        call.respond(blocking { journal.day(session.accountId, call.parameters["householdId"], call.parameters["personId"], q["date"], q["type"]) })
    }.describe {
        summary = "Journal of one calendar day"
        description = "Parents only. Midnight to midnight in the household time zone. One lane per enabled group (three at most), " +
            "the outings band, every entry touching the day (newest first, nested under an outing), and with a type filter its figures."
        tag("journal")
        parameters {
            query("date") { description = "YYYY-MM-DD, default today" }
            query("type") { description = "sleep, feeds, diapers, tummy_time, medication, outings, contractions" }
        }
        responses {
            HttpStatusCode.OK {
                description = "The day"
                schema = jsonSchema<JournalDayResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.VALIDATION_FAILED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }

    get(ApiPaths.HOUSEHOLD_PERSON_JOURNAL_PERIOD) {
        val session = call.session(sessions)
        val q = call.request.queryParameters
        call.respond(
            blocking {
                journal.period(session.accountId, call.parameters["householdId"], call.parameters["personId"], q["view"], q["start"], q["types"], q["measure"])
            },
        )
    }.describe {
        summary = "Journal of a calendar week or month"
        description = "Parents only. week: Monday to Sunday around start, the chosen types (sleep and feeds by default) as " +
            "segments and grouped dots, and sleep, feeds, diapers per day. month: the calendar month around start, one value " +
            "per day of the measure, its average, the previous month's average, the longest night sleep (sleep)."
        tag("journal")
        parameters {
            query("view") { description = "week or month" }
            query("start") { description = "A date in the week or month, default today" }
            query("types") { description = "week: comma separated groups" }
            query("measure") { description = "month: sleep (default), feeds or diapers" }
        }
        responses {
            HttpStatusCode.OK {
                description = "The period"
                schema = jsonSchema<JournalPeriodResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.VALIDATION_FAILED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }
}
