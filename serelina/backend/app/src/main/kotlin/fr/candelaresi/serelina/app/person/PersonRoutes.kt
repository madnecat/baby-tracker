package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.BirthRequest
import fr.candelaresi.serelina.contract.CreateChildRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.SetFeatureRequest
import fr.candelaresi.serelina.contract.UpdateChildRequest
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.openapi.Operation
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.utils.io.ExperimentalKtorApi

/**
 * Les routes des enfants et des fonctions à la carte (B-106 ; docs/v1/api.md, « Personnes et fonctions à
 * la carte »). Comme un contrôleur ASP.NET mince : lire la requête, appeler le service, répondre.
 * Toutes pour les parents seulement (P). Chacune répond la personne, dans le format de `GET /me`.
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.personRoutes(sessions: SessionService, children: ChildService, features: FeatureService) {
    post(ApiPaths.HOUSEHOLD_PERSONS) {
        val session = call.session(sessions)
        val request = call.receive<CreateChildRequest>()
        call.respond(HttpStatusCode.Created, blocking { children.create(session.accountId, call.parameters["householdId"], request) })
    }.describe {
        summary = "Add a child"
        description = "Parents only. Born (birthDate) or expected (dueDate), never both. The name is optional only " +
            "for an expected child. The essential features are enabled: breastfeeding, bottle, diapers, sleep, medication_temperature."
        tag("persons")
        requiresClientHeader()
        requestBody { schema = jsonSchema<CreateChildRequest>() }
        personResponse(HttpStatusCode.Created, "The new child")
    }

    patch(ApiPaths.HOUSEHOLD_PERSON) {
        val session = call.session(sessions)
        val request = call.receive<UpdateChildRequest>()
        call.respond(blocking { children.edit(session.accountId, call.parameters["householdId"], call.parameters["personId"], request) })
    }.describe {
        summary = "Edit a child"
        description = "Parents only. Only the fields sent change. An empty displayName clears the name of an expected child. " +
            "A birth goes through /birth. growthReference is kept when sex changes (asked only once)."
        tag("persons")
        requiresClientHeader()
        requestBody { schema = jsonSchema<UpdateChildRequest>() }
        personResponse(HttpStatusCode.OK, "The child")
    }

    post(ApiPaths.HOUSEHOLD_PERSON_BIRTH) {
        val session = call.session(sessions)
        val request = call.receive<BirthRequest>()
        call.respond(blocking { children.birth(session.accountId, call.parameters["householdId"], call.parameters["personId"], request) })
    }.describe {
        summary = "Record the birth of an expected child"
        description = "Parents only. The date only, no time. Enables the child's essential features (unless chosen before), " +
            "and turns contractions off on the adult profiles when no other child is expected (their history stays)."
        tag("persons")
        requiresClientHeader()
        requestBody { schema = jsonSchema<BirthRequest>() }
        personResponse(HttpStatusCode.OK, "The child, born", ErrorCode.ALREADY_BORN)
    }

    delete(ApiPaths.HOUSEHOLD_PERSON) {
        val session = call.session(sessions)
        blocking { children.delete(session.accountId, call.parameters["householdId"], call.parameters["personId"]) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Delete a child and all their entries"
        description = "Parents only. Cannot be undone: the app asks for confirmation first. Adult profiles are not deleted here."
        tag("persons")
        requiresClientHeader()
        responses {
            HttpStatusCode.NoContent { description = "Child deleted" }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }

    put(ApiPaths.HOUSEHOLD_PERSON_FEATURE) {
        val session = call.session(sessions)
        val request = call.receive<SetFeatureRequest>()
        val params = call.parameters
        call.respond(blocking { features.set(session.accountId, params["householdId"], params["personId"], params["feature"], request) })
    }.describe {
        summary = "Turn a feature on or off for a person"
        description = "Parents only. A child: every feature but contractions. An adult profile: medication_temperature and contractions. " +
            "Turning a feature off hides its entries, never deletes them."
        tag("persons")
        requiresClientHeader()
        requestBody { schema = jsonSchema<SetFeatureRequest>() }
        personResponse(HttpStatusCode.OK, "The person, with their enabled features")
    }
}

/** La réponse commune : la personne, et les erreurs de toutes ces routes (plus [extra]). */
@OptIn(ExperimentalKtorApi::class)
private fun Operation.Builder.personResponse(status: HttpStatusCode, text: String, vararg extra: ErrorCode) {
    responses {
        status {
            description = text
            schema = jsonSchema<MePerson>()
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
