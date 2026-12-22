package fr.candelaresi.serelina.persistence.admin

import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.admin.AdminActionKind
import fr.candelaresi.serelina.domain.admin.AdminReason
import fr.candelaresi.serelina.persistence.schema.AdminActionsTable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Instant
import java.util.UUID

// Le journal des actions de l'administration (B-114, H10.19) : on y ajoute, on ne le réécrit pas (droits V001).

data class AdminActionRow(val action: AdminActionKind, val targetAccountId: AccountId, val reason: AdminReason?, val createdAt: Instant)

/** À appeler dans la transaction de l'action elle-même : pas d'action sans sa ligne, ni l'inverse. */
fun JdbcTransaction.insertAdminAction(admin: AccountId, action: AdminActionKind, target: AccountId, reason: AdminReason?, now: Instant) {
    AdminActionsTable.insert {
        it[id] = UUID.randomUUID()
        it[adminAccountId] = admin
        it[AdminActionsTable.action] = action.code
        it[targetAccountId] = target
        it[AdminActionsTable.reason] = reason?.code
        it[createdAt] = now
    }
}

/** Les [limit] dernières actions, la plus récente d'abord. */
fun JdbcTransaction.listAdminActions(limit: Int): List<AdminActionRow> =
    AdminActionsTable.selectAll()
        .orderBy(AdminActionsTable.createdAt to SortOrder.DESC, AdminActionsTable.id to SortOrder.ASC)
        .limit(limit)
        .map {
            AdminActionRow(
                action = AdminActionKind.trusted(it[AdminActionsTable.action]),
                targetAccountId = it[AdminActionsTable.targetAccountId],
                reason = it[AdminActionsTable.reason]?.let(AdminReason::trusted),
                createdAt = it[AdminActionsTable.createdAt],
            )
        }
