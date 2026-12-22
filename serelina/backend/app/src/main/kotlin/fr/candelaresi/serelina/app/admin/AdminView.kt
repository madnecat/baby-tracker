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

internal fun Account.toAdminResponse(household: AdminAccountHousehold?, createdAt: Instant, lastUsedAt: Instant?, isAdmin: Boolean) =
    AdminAccountResponse(
        id = id.toString(),
        household = household,
        createdAt = createdAt.toString(),
        lastUsedAt = lastUsedAt?.toString(),
        status = status.code,
        isAdmin = isAdmin,
    )
