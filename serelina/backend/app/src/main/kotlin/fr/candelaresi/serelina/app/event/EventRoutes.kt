package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.contract.TimerActionRequest
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.Operation
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.utils.io.ExperimentalKtorApi

/**
 * Les routes des saisies et des minuteurs (B-107 ; docs/v1/api.md, « Saisies et minuteurs »). Minces, comme un
 * contrôleur ASP.NET : lire la requête, appeler le service, répondre. Parents et aidants (pour les enfants).
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.eventRoutes(sessions: SessionService, events: EventService, timers: TimerService) {
    put(ApiPaths.HOUSEHOLD_EVENT) {
        val session = call.session(sessions)
        val request = call.receive<PutEventRequest>()
        val saved = blocking { events.put(session.accountId, call.parameters["householdId"], call.parameters["eventId"], request) }
        call.respond(if (saved.created) HttpStatusCode.Created else HttpStatusCode.OK, saved.event)
    }.describe {
        summary = "Record an entry (or start a timer)"
        description = "Parents, and caregivers for children. The app chooses the id: sending the same id again for the same " +
            "person and type answers 200 with the entry as it is (network retry, double tap). No endedAt starts a timer " +
            "(breastfeeding, sleep, outing, tummy_time, contraction): two at most per person, never two of the same type. " +
            "A breastfeeding timer needs details.firstSide. A medication entry copies the dose of its medication unless sent."
        tag("events")
        requiresClientHeader()
        requestBody { schema = jsonSchema<PutEventRequest>() }
        responses {
            HttpStatusCode.Created {
                description = "Entry recorded"
                schema = jsonSchema<EventResponse>()
            }
            HttpStatusCode.OK {
                description = "This id was already recorded for the same person and type: nothing changed"
                schema = jsonSchema<EventResponse>()
            }
        }
        eventErrors(ErrorCode.FEATURE_DISABLED, ErrorCode.TIMER_LIMIT_REACHED, ErrorCode.EVENT_ID_CONFLICT)
    }

    post(ApiPaths.HOUSEHOLD_EVENT_TIMER) {
        val session = call.session(sessions)
        val request = call.receive<TimerActionRequest>()
        call.respond(blocking { timers.act(session.accountId, call.parameters["householdId"], call.parameters["eventId"], request) })
    }.describe {
        summary = "Pause, resume, switch side or stop a running timer"
        description = "Parents, and caregivers for children. The server works out pauses and the time on each side. " +
            "at defaults to now. Pause, resume and switchSide are for breastfeeding only. side is the side wanted with switchSide " +
            "(absent: the other one). A pause or a side already set by another phone changes nothing."
        tag("events")
        requiresClientHeader()
        requestBody { schema = jsonSchema<TimerActionRequest>() }
        eventResponse(ErrorCode.TIMER_NOT_RUNNING)
    }

    patch(ApiPaths.HOUSEHOLD_EVENT) {
        val session = call.session(sessions)
        val request = call.receive<PatchEventRequest>()
        call.respond(blocking { events.patch(session.accountId, call.parameters["householdId"], call.parameters["eventId"], request) })
    }.describe {
        summary = "Correct an entry"
        description = "Times or details fields: the fields sent replace the old ones, null removes one, the others stay. " +
            "An end given to a running timer stops it. A caregiver changes their own entries and the timers of children."
        tag("events")
        requiresClientHeader()
        requestBody { schema = jsonSchema<PatchEventRequest>() }
        eventResponse(ErrorCode.TIMER_NOT_RUNNING)
    }

    delete(ApiPaths.HOUSEHOLD_EVENT) {
        val session = call.session(sessions)
        blocking { events.delete(session.accountId, call.parameters["householdId"], call.parameters["eventId"]) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Delete an entry"
        description = "A caregiver deletes only their own entries. Undo in the app sends the same entry again with PUT."
        tag("events")
        requiresClientHeader()
        responses {
            HttpStatusCode.NoContent { description = "Entry deleted" }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }
}

@OptIn(ExperimentalKtorApi::class)
private fun Operation.Builder.eventResponse(vararg extra: ErrorCode) {
    responses {
        HttpStatusCode.OK {
            description = "The entry"
            schema = jsonSchema<EventResponse>()
        }
    }
    eventErrors(*extra)
}

/** Les erreurs de toutes ces routes, plus [extra]. */
@OptIn(ExperimentalKtorApi::class)
private fun Operation.Builder.eventErrors(vararg extra: ErrorCode) {
    responses {
        errors(
            ErrorCode.CLIENT_HEADER_MISSING,
            ErrorCode.UNAUTHENTICATED,
            ErrorCode.ACCOUNT_BLOCKED,
            ErrorCode.VALIDATION_FAILED,
            ErrorCode.EVENT_TIMES_INVALID,
            ErrorCode.FORBIDDEN_ROLE,
            ErrorCode.NOT_FOUND,
            *extra,
        )
    }
}
