package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.contract.CreateInvitationRequest
import fr.candelaresi.serelina.contract.CreateInvitationResponse
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.InvitationId
import fr.candelaresi.serelina.domain.household.Invitation
import fr.candelaresi.serelina.domain.household.Role
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.household.insertInvitation
import fr.candelaresi.serelina.persistence.household.revokeInvitation
import java.time.Clock
import java.time.Instant

/** Inviter et annuler une invitation, côté parent (B-105 ; écrans H5.2, H7.6, H5.1). */
class InvitationService(
    private val database: Database,
    private val access: HouseholdAccess,
    private val links: InvitationLinks,
    private val clock: Clock,
) {
    /** `POST /households/{h}/invitations` : le lien (pour le QR code ou à partager), valable 7 jours. */
    fun create(accountId: AccountId, rawHouseholdId: String?, request: CreateInvitationRequest): CreateInvitationResponse {
        val role = Role.parse(request.role) ?: invalid("role", "Role must be parent or caregiver")
        val id = access.parent(accountId, rawHouseholdId).householdId
        val token = InvitationLinks.generate()
        val invitation = Invitation.create(id, role, Instant.now(clock))
        database.inHousehold(id) { insertInvitation(invitation, checkNotNull(InvitationLinks.hashOf(token)), accountId) }
        AppLog.info(LogEvent.HOUSEHOLD_INVITATION_CREATED, LogField.HOUSEHOLD_ID to id.value, LogField.ROLE to role.code)
        return CreateInvitationResponse(
            id = invitation.id.value.toString(),
            url = links.url(token),
            role = role.code,
            expiresAt = invitation.expiresAt.toString(),
        )
    }

    /** `DELETE /households/{h}/invitations/{id}` : seulement une invitation encore en attente, sinon `404`. */
    fun revoke(accountId: AccountId, rawHouseholdId: String?, rawInvitationId: String?) {
        val invitation = rawInvitationId?.let(::parseUuid)?.let(::InvitationId) ?: throw notFound()
        val id = access.parent(accountId, rawHouseholdId).householdId
        val now = Instant.now(clock)
        if (!database.inHousehold(id) { revokeInvitation(id, invitation, now) }) throw notFound()
        AppLog.info(LogEvent.HOUSEHOLD_INVITATION_REVOKED, LogField.HOUSEHOLD_ID to id.value)
    }
}
