package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.ClientAddress
import fr.candelaresi.serelina.app.auth.MeService
import fr.candelaresi.serelina.app.auth.SessionService
import fr.candelaresi.serelina.app.auth.session
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.CreateInvitationRequest
import fr.candelaresi.serelina.contract.CreateInvitationResponse
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.InvitationInspectResponse
import fr.candelaresi.serelina.contract.InvitationTokenRequest
import fr.candelaresi.serelina.contract.MeResponse
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.post
import io.ktor.utils.io.ExperimentalKtorApi

/**
 * Les routes des invitations (B-105 ; docs/v1/api.md) : créer et annuler (parents), voir puis accepter
 * (la personne invitée). Le jeton passe toujours dans le corps, jamais dans l'adresse.
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.invitationRoutes(
    sessions: SessionService,
    invitations: InvitationService,
    joins: JoinService,
    me: MeService,
    clientAddress: ClientAddress,
) {
    post(ApiPaths.HOUSEHOLD_INVITATIONS) {
        val session = call.session(sessions)
        val request = call.receive<CreateInvitationRequest>()
        val created = blocking { invitations.create(session.accountId, call.parameters["householdId"], request) }
        call.respond(HttpStatusCode.Created, created)
    }.describe {
        summary = "Invite a parent or a caregiver"
        description = "Parents only. The link (for the QR code or to share) is valid 7 days, works once, " +
            "and can be cancelled. It is shown only in this response."
        tag("household")
        requiresClientHeader()
        requestBody { schema = jsonSchema<CreateInvitationRequest>() }
        responses {
            HttpStatusCode.Created {
                description = "The invitation"
                schema = jsonSchema<CreateInvitationResponse>()
            }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.NOT_FOUND,
            )
        }
    }

    delete(ApiPaths.HOUSEHOLD_INVITATION) {
        val session = call.session(sessions)
        blocking { invitations.revoke(session.accountId, call.parameters["householdId"], call.parameters["invitationId"]) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Cancel an invitation"
        description = "Parents only. Only a pending invitation; a used, cancelled or expired one answers NOT_FOUND."
        tag("household")
        requiresClientHeader()
        responses {
            HttpStatusCode.NoContent { description = "Invitation cancelled" }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.FORBIDDEN_ROLE,
                ErrorCode.NOT_FOUND,
            )
        }
    }

    post(ApiPaths.INVITATIONS_INSPECT) {
        val request = call.receive<InvitationTokenRequest>()
        val ip = clientAddress.of(call)
        call.respond(blocking { joins.inspect(request, ip) })
    }.describe {
        summary = "Check an invitation"
        description = "Public. Who invites, the children's first names, the role and the expiry, without using the link. " +
            "20 invalid links per IP address in 15 minutes, then TOO_MANY_ATTEMPTS."
        tag("household")
        requiresClientHeader()
        requestBody { schema = jsonSchema<InvitationTokenRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "The invitation is valid"
                schema = jsonSchema<InvitationInspectResponse>()
            }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.INVITATION_INVALID, ErrorCode.TOO_MANY_ATTEMPTS)
        }
    }

    post(ApiPaths.INVITATIONS_ACCEPT) {
        val session = call.session(sessions)
        val request = call.receive<InvitationTokenRequest>()
        val ip = clientAddress.of(call)
        blocking { joins.accept(session.accountId, request, ip) }
        call.respond(blocking { me.of(session.accountId) })
    }.describe {
        summary = "Accept an invitation"
        description = "Signed in. Joins the household with the invitation's role. Your current household is deleted " +
            "if it is empty (only your own adult profile); otherwise ALREADY_IN_HOUSEHOLD (one household per account in v1.0)."
        tag("household")
        requiresClientHeader()
        requestBody { schema = jsonSchema<InvitationTokenRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "Joined. The account, like GET /me."
                schema = jsonSchema<MeResponse>()
            }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.INVITATION_INVALID,
                ErrorCode.ALREADY_MEMBER,
                ErrorCode.ALREADY_IN_HOUSEHOLD,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }
}
