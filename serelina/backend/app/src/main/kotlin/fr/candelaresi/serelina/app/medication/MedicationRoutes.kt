package fr.candelaresi.serelina.app.medication

import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MedicationPresetResponse
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.domain.medication.MedicationPresets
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
 * Les routes des médicaments (B-108 ; docs/v1/api.md, « Médicaments »). Minces, comme un contrôleur
 * ASP.NET : lire la requête, appeler le service, répondre. Donner une dose : `PUT …/events/{id}` (B-107).
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.medicationRoutes(sessions: SessionService, medications: MedicationService) {
    get(ApiPaths.MEDICATION_PRESETS) {
        call.session(sessions)
        // `personKind=child` : seulement les préréglages d'un enfant (jamais une dose d'adulte pré-remplie pour lui).
        val kind = call.request.queryParameters["personKind"]
        call.respond(MedicationPresets.all.filter { kind == null || it.personKind.code == kind }.map { it.toResponse() })
    }.describe {
        summary = "Medication presets"
        description = "Signed in. Paracetamol, ibuprofen, vitamin D and iron, for a child and for an adult (personKind=child or adult " +
            "keeps one kind; the app asks for the kind of the person it adds to): the app prefills " +
            "the form with them. A child preset has no dose (it depends on weight). country is accepted (FR, GB…): " +
            "the list is the same everywhere in v1.0. Guidance only, not medical advice."
        tag("medications")
        responses {
            HttpStatusCode.OK {
                description = "The presets"
                schema = jsonSchema<List<MedicationPresetResponse>>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED)
        }
    }

    get(ApiPaths.HOUSEHOLD_PERSON_MEDICATIONS) {
        val session = call.session(sessions)
        call.respond(blocking { medications.list(session.accountId, call.parameters["householdId"], call.parameters["personId"]) })
    }.describe {
        summary = "Medications of a person, with when the next dose is possible"
        description = "Parents, and caregivers for children. Active medications only. The state comes from the real " +
            "times of the doses: canGiveNow, nextPossibleAt (may be past), dosesLast24h, givenToday (once a day)."
        tag("medications")
        responses {
            HttpStatusCode.OK {
                description = "The medications"
                schema = jsonSchema<List<MedicationResponse>>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.NOT_FOUND)
        }
    }

    post(ApiPaths.HOUSEHOLD_PERSON_MEDICATIONS) {
        val session = call.session(sessions)
        val request = call.receive<MedicationRequest>()
        val saved = blocking { medications.create(session.accountId, call.parameters["householdId"], call.parameters["personId"], request) }
        call.respond(if (saved.created) HttpStatusCode.Created else HttpStatusCode.OK, saved.medication)
    }.describe {
        summary = "Add a medication"
        description = "Parents only. presetKey (a preset for this kind of person) or name (\"Other…\"). Rule: intervalMinutes, " +
            "or daily, or neither (as needed); maxDosesPer24h absent means no maximum. One medication per preset (or name): " +
            "an active one answers MEDICATION_ALREADY_EXISTS, a removed one comes back (200) with its doses."
        tag("medications")
        requiresClientHeader()
        requestBody { schema = jsonSchema<MedicationRequest>() }
        medicationResponse(HttpStatusCode.Created, "The new medication", ErrorCode.FEATURE_DISABLED, ErrorCode.MEDICATION_ALREADY_EXISTS)
    }

    put(ApiPaths.HOUSEHOLD_MEDICATION) {
        val session = call.session(sessions)
        val request = call.receive<MedicationRequest>()
        call.respond(blocking { medications.replace(session.accountId, call.parameters["householdId"], call.parameters["medicationId"], request) })
    }.describe {
        summary = "Edit a medication"
        description = "Parents only. The whole form replaces the medication (fields left out are cleared); presetKey and " +
            "a preset's name do not change."
        tag("medications")
        requiresClientHeader()
        requestBody { schema = jsonSchema<MedicationRequest>() }
        medicationResponse(HttpStatusCode.OK, "The medication", ErrorCode.MEDICATION_ALREADY_EXISTS)
    }

    delete(ApiPaths.HOUSEHOLD_MEDICATION) {
        val session = call.session(sessions)
        blocking { medications.archive(session.accountId, call.parameters["householdId"], call.parameters["medicationId"]) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Remove a medication"
        description = "Parents only. It leaves the list; its doses stay in the history."
        tag("medications")
        requiresClientHeader()
        responses {
            HttpStatusCode.NoContent { description = "Medication removed" }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED, ErrorCode.FORBIDDEN_ROLE, ErrorCode.NOT_FOUND)
        }
    }
}

@OptIn(ExperimentalKtorApi::class)
private fun Operation.Builder.medicationResponse(status: HttpStatusCode, text: String, vararg extra: ErrorCode) {
    responses {
        status {
            description = text
            schema = jsonSchema<MedicationResponse>()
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
