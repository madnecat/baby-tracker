package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.FreezerBagIdsRequest
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerBagsResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.SetFreezerEnabledRequest
import fr.candelaresi.serelina.contract.ThawPlanResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.JsonSchema
import io.ktor.openapi.Operation
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.utils.io.ExperimentalKtorApi

/**
 * Les routes du congélateur du foyer (B-110 ; docs/v1/api.md, « Congélateur »). Minces, comme un contrôleur
 * ASP.NET : lire la requête, appeler le service, répondre. L'aidant lit, décongèle et annule
 * sa propre décongélation ; le reste est réservé aux parents (décision de Thomas, 21 déc.).
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.freezerRoutes(sessions: SessionService, freezer: FreezerService) {
    get(ApiPaths.HOUSEHOLD_FREEZER) {
        val session = call.session(sessions)
        call.respond(blocking { freezer.read(session.accountId, call.parameters["householdId"]) })
    }.describe {
        summary = "The household freezer"
        description = "Parents and caregiver. Summary, bags in the freezer (soonest to expire first, with days left), " +
            "history (thawed, expired, thrown away; latest first, 30 at most), next bag number, last quantity. " +
            "\"Expired\" is computed when read. Readable even when the freezer is turned off (enabled: false)."
        tag("freezer")
        responses {
            HttpStatusCode.OK {
                description = "The freezer"
                schema = jsonSchema<FreezerResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.NOT_FOUND)
        }
    }

    put(ApiPaths.HOUSEHOLD_FREEZER_ENABLED) {
        val session = call.session(sessions)
        val request = call.receive<SetFreezerEnabledRequest>()
        call.respond(blocking { freezer.setEnabled(session.accountId, call.parameters["householdId"], request) })
    }.describe {
        summary = "Turn the household freezer on or off"
        description = "Parents only. One switch for the whole household (Household → Freezer). Turning it off keeps the bags."
        tag("freezer")
        requiresClientHeader()
        requestBody { schema = jsonSchema<SetFreezerEnabledRequest>() }
        freezerResponse(HttpStatusCode.OK, "The freezer", jsonSchema<FreezerResponse>(), ErrorCode.FORBIDDEN_ROLE)
    }

    post(ApiPaths.HOUSEHOLD_FREEZER_BAGS) {
        val session = call.session(sessions)
        val request = call.receive<CreateFreezerBagRequest>()
        call.respond(HttpStatusCode.Created, blocking { freezer.create(session.accountId, call.parameters["householdId"], request) })
    }.describe {
        summary = "Freeze a bag"
        description = "Parents only. quantityMl (1 to 500). Without frozenOn: today; without expiresOn: 4 months later; without " +
            "reference: the next number. A typed number is at most 10 above the highest, never a number already used."
        tag("freezer")
        requiresClientHeader()
        requestBody { schema = jsonSchema<CreateFreezerBagRequest>() }
        freezerResponse(HttpStatusCode.Created, "The new bag", jsonSchema<FreezerBagResponse>(), ErrorCode.FORBIDDEN_ROLE, ErrorCode.FEATURE_DISABLED, ErrorCode.FREEZER_REFERENCE_TAKEN)
    }

    patch(ApiPaths.HOUSEHOLD_FREEZER_BAG) {
        val session = call.session(sessions)
        val request = call.receive<UpdateFreezerBagRequest>()
        call.respond(blocking { freezer.update(session.accountId, call.parameters["householdId"], call.parameters["bagId"], request) })
    }.describe {
        summary = "Edit a bag still in the freezer"
        description = "Parents only. A field left out does not change; notes \"\" clears the note. Moving frozenOn without expiresOn moves the expiry (4 months)."
        tag("freezer")
        requiresClientHeader()
        requestBody { schema = jsonSchema<UpdateFreezerBagRequest>() }
        freezerResponse(
            HttpStatusCode.OK,
            "The bag",
            jsonSchema<FreezerBagResponse>(),
            ErrorCode.FORBIDDEN_ROLE,
            ErrorCode.FEATURE_DISABLED,
            ErrorCode.FREEZER_REFERENCE_TAKEN,
            ErrorCode.FREEZER_BAG_NOT_FROZEN,
        )
    }

    post(ApiPaths.HOUSEHOLD_FREEZER_BAG_DISCARD) {
        val session = call.session(sessions)
        call.respond(blocking { freezer.discard(session.accountId, call.parameters["householdId"], call.parameters["bagId"]) })
    }.describe {
        summary = "Throw a bag away"
        description = "Parents only. The bag goes to the history as thrown away (discarded)."
        tag("freezer")
        requiresClientHeader()
        freezerResponse(HttpStatusCode.OK, "The bag", jsonSchema<FreezerBagResponse>(), ErrorCode.FORBIDDEN_ROLE, ErrorCode.FEATURE_DISABLED, ErrorCode.FREEZER_BAG_NOT_FROZEN)
    }

    get(ApiPaths.HOUSEHOLD_FREEZER_THAW_PLAN) {
        val session = call.session(sessions)
        val targetMl = call.request.queryParameters["targetMl"]
        call.respond(blocking { freezer.plan(session.accountId, call.parameters["householdId"], targetMl) })
    }.describe {
        summary = "Which bags to thaw for a bottle"
        description = "targetMl (1 to 2000) in the query. Up to three options of whole bags, the suggested one first " +
            "(same calculation as 0.20: prefers bags about to expire). Read only: nothing changes until thaw."
        tag("freezer")
        parameters { query("targetMl") { description = "The bottle, in ml" } }
        responses {
            HttpStatusCode.OK {
                description = "The options"
                schema = jsonSchema<ThawPlanResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.VALIDATION_FAILED, ErrorCode.NOT_FOUND)
        }
    }

    post(ApiPaths.HOUSEHOLD_FREEZER_THAW) {
        val session = call.session(sessions)
        val request = call.receive<FreezerBagIdsRequest>()
        call.respond(blocking { freezer.thaw(session.accountId, call.parameters["householdId"], request) })
    }.describe {
        summary = "Thaw bags"
        description = "Parents and caregiver. bagIds (1 to 50). All or nothing: if one bag is no longer in the freezer, nothing changes (FREEZER_BAG_NOT_FROZEN)."
        tag("freezer")
        requiresClientHeader()
        requestBody { schema = jsonSchema<FreezerBagIdsRequest>() }
        freezerResponse(HttpStatusCode.OK, "The thawed bags", jsonSchema<FreezerBagsResponse>(), ErrorCode.FEATURE_DISABLED, ErrorCode.FREEZER_BAG_NOT_FROZEN)
    }

    post(ApiPaths.HOUSEHOLD_FREEZER_UNTHAW) {
        val session = call.session(sessions)
        val request = call.receive<FreezerBagIdsRequest>()
        call.respond(blocking { freezer.unthaw(session.accountId, call.parameters["householdId"], request) })
    }.describe {
        summary = "Undo a thaw"
        description = "bagIds, all or nothing, within one hour of the thaw and before the expiry date (FREEZER_UNDO_UNAVAILABLE). " +
            "A parent can undo any thaw; the caregiver only the bags they thawed (FORBIDDEN_ROLE)."
        tag("freezer")
        requiresClientHeader()
        requestBody { schema = jsonSchema<FreezerBagIdsRequest>() }
        freezerResponse(
            HttpStatusCode.OK,
            "The bags back in the freezer",
            jsonSchema<FreezerBagsResponse>(),
            ErrorCode.FORBIDDEN_ROLE,
            ErrorCode.FEATURE_DISABLED,
            ErrorCode.FREEZER_UNDO_UNAVAILABLE,
            ErrorCode.FREEZER_REFERENCE_TAKEN,
        )
    }
}

@OptIn(ExperimentalKtorApi::class)
private fun Operation.Builder.freezerResponse(status: HttpStatusCode, text: String, body: JsonSchema, vararg extra: ErrorCode) {
    responses {
        status {
            description = text
            schema = body
        }
        errors(
            ErrorCode.CLIENT_HEADER_MISSING,
            ErrorCode.UNAUTHENTICATED,
            ErrorCode.ACCOUNT_BLOCKED,
            ErrorCode.VALIDATION_FAILED,
            ErrorCode.NOT_FOUND,
            *extra,
        )
    }
}
