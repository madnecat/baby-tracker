package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.person.toMePerson
import fr.candelaresi.serelina.contract.HouseholdMember
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.PendingInvitation
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.persistence.household.MemberRow
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.listMembers
import fr.candelaresi.serelina.persistence.household.listPendingInvitations
import fr.candelaresi.serelina.persistence.household.listPersons
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Instant

// Le foyer dans le format de l'API (B-105) : l'écran Foyer (H5.1), aussi répondu après un réglage (B-113).

internal fun JdbcTransaction.householdView(id: HouseholdId, now: Instant): HouseholdResponse {
    val household = findHousehold(id) ?: throw notFound()
    return HouseholdResponse(
        id = id.value.toString(),
        timezone = household.timezone.value,
        nightStart = household.nightStart.toString(),
        nightEnd = household.nightEnd.toString(),
        freezerEnabled = household.freezerEnabled,
        persons = listPersons(id, childrenOnly = false).map { it.toMePerson() },
        members = listMembers(id).map { it.toResponse() },
        invitations = listPendingInvitations(id, now).map {
            PendingInvitation(
                id = it.id.value.toString(),
                role = it.role.code,
                createdAt = it.createdAt.toString(),
                expiresAt = it.expiresAt.toString(),
            )
        },
    )
}

internal fun MemberRow.toResponse() = HouseholdMember(
    accountId = accountId.value.toString(),
    displayName = displayName,
    role = role.code,
    joinedAt = joinedAt.toString(),
    entryCount = entryCount,
)
