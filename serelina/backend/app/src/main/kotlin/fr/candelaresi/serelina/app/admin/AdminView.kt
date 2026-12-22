package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.contract.AdminAccountHousehold
import fr.candelaresi.serelina.contract.AdminAccountResponse
import fr.candelaresi.serelina.contract.AdminAction
import fr.candelaresi.serelina.contract.AdminBackup
import fr.candelaresi.serelina.contract.AdminHousehold
import fr.candelaresi.serelina.domain.account.Account
import fr.candelaresi.serelina.domain.admin.HouseholdCounts
import fr.candelaresi.serelina.persistence.admin.AdminActionRow
import fr.candelaresi.serelina.persistence.admin.BackupRunRow
import fr.candelaresi.serelina.persistence.household.MembershipRow
import java.time.Instant

// Du domaine et de la base vers les réponses de l'administration (B-114). Jamais un prénom ni une adresse.

internal fun HouseholdCounts.toResponse() = AdminHousehold(
    id = id.toString(),
    members = members,
    children = children,
    entryCount = entries,
    createdAt = createdAt.toString(),
    lastActivityAt = lastActivityAt.toString(),
)

internal fun BackupRunRow.toResponse() = AdminBackup(kind, status, finishedAt.toString(), sizeBytes, diskFreePercent)

internal fun AdminActionRow.toResponse() = AdminAction(action.code, targetAccountId.toString(), reason?.code, createdAt.toString())

internal fun Account.toAdminResponse(membership: MembershipRow?, createdAt: Instant, lastUsedAt: Instant?, isAdmin: Boolean) =
    AdminAccountResponse(
        id = id.toString(),
        household = membership?.let { AdminAccountHousehold(it.householdId.toString(), it.role.code) },
        createdAt = createdAt.toString(),
        lastUsedAt = lastUsedAt?.toString(),
        status = when {
            isBlocked -> "blocked"
            !isVerified -> "unverified"
            else -> "active"
        },
        isAdmin = isAdmin,
    )
