package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.toMePerson
import fr.candelaresi.serelina.contract.HouseholdMember
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.PendingInvitation
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.household.findHousehold
import fr.candelaresi.serelina.persistence.household.listMembers
import fr.candelaresi.serelina.persistence.household.listPendingInvitations
import fr.candelaresi.serelina.persistence.household.listPersons
import java.time.Clock
import java.time.Instant

/** L'écran Foyer (H5.1) : `GET /households/{householdId}`, pour les parents (B-105). */
class HouseholdService(
    private val database: Database,
    private val access: HouseholdAccess,
    private val clock: Clock,
) {
    fun view(accountId: AccountId, rawHouseholdId: String?): HouseholdResponse {
        val membership = access.parent(accountId, rawHouseholdId)
        val id = membership.householdId
        val now = Instant.now(clock)
        return database.inHousehold(id) {
            val household = findHousehold(id) ?: throw notFound()
            HouseholdResponse(
                id = id.value.toString(),
                timezone = household.timezone.value,
                nightStart = household.nightStart.toString(),
                nightEnd = household.nightEnd.toString(),
                persons = listPersons(childrenOnly = false).map { it.toMePerson() },
                members = listMembers(id).map {
                    HouseholdMember(
                        accountId = it.accountId.value.toString(),
                        displayName = it.displayName,
                        role = it.role.code,
                        joinedAt = it.joinedAt.toString(),
                        entryCount = it.entryCount,
                    )
                },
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
    }
}
