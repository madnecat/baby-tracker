package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.contract.TimerActionRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.util.UUID
import kotlin.test.assertEquals

// Outils des tests des saisies (B-107). L'horloge des tests est le 2026-03-29 à 01:30 UTC (FIXED_CLOCK) :
// les saisies ont lieu un peu avant.

fun eventPath(householdId: String, eventId: String) =
    ApiPaths.HOUSEHOLD_EVENT.replace("{householdId}", householdId).replace("{eventId}", eventId)

fun details(text: String): JsonObject = Json.parseToJsonElement(text).jsonObject

fun putRequest(
    personId: String,
    type: String,
    startedAt: String = "2026-03-29T01:00:00Z",
    endedAt: String? = null,
    details: String = "{}",
    medicationId: String? = null,
) = PutEventRequest(personId, type, startedAt, endedAt, medicationId, details(details))

suspend fun HttpClient.putEvent(
    who: Someone,
    request: PutEventRequest,
    eventId: String = UUID.randomUUID().toString(),
    householdId: String = who.householdId,
): HttpResponse = put(eventPath(householdId, eventId)) { withBearer(who.token); setBody(request) }

/** Une saisie créée (`201`). */
suspend fun HttpClient.newEvent(who: Someone, request: PutEventRequest, eventId: String = UUID.randomUUID().toString()): EventResponse {
    val response = putEvent(who, request, eventId)
    assertEquals(201, response.status.value)
    return response.body()
}

suspend fun HttpClient.timer(who: Someone, eventId: String, action: String, at: String? = null, householdId: String = who.householdId, side: String? = null): HttpResponse =
    post(ApiPaths.HOUSEHOLD_EVENT_TIMER.replace("{householdId}", householdId).replace("{eventId}", eventId)) {
        withBearer(who.token)
        setBody(TimerActionRequest(action, at, side))
    }

suspend fun HttpClient.patchEvent(who: Someone, eventId: String, request: PatchEventRequest, householdId: String = who.householdId): HttpResponse =
    patch(eventPath(householdId, eventId)) { withBearer(who.token); setBody(request) }

suspend fun HttpClient.deleteEvent(who: Someone, eventId: String, householdId: String = who.householdId): HttpResponse =
    delete(eventPath(householdId, eventId)) { withBearer(who.token) }
