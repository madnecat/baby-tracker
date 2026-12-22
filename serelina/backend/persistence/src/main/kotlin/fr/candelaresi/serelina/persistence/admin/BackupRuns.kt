package fr.candelaresi.serelina.persistence.admin

import fr.candelaresi.serelina.persistence.schema.BackupRunsTable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.andWhere
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Instant

// L'état des sauvegardes (B-114, écran « Serveur » H10.18) : écrit par la sauvegarde (B-116), lu par l'app.

/** [sizeBytes] : toutes les sauvegardes gardées, vide si celle-ci a échoué (operations.md). */
data class BackupRunRow(val kind: String, val status: String, val finishedAt: Instant, val sizeBytes: Long?, val diskFreePercent: Int?)

/** La dernière sauvegarde, ou `null` s'il n'y en a pas encore. [onlySucceeded] : la dernière réussie. */
fun JdbcTransaction.latestBackup(onlySucceeded: Boolean = false): BackupRunRow? {
    val query = BackupRunsTable.selectAll()
    if (onlySucceeded) query.andWhere { BackupRunsTable.status eq "ok" }
    return query.orderBy(BackupRunsTable.finishedAt to SortOrder.DESC).limit(1).singleOrNull()?.let {
        BackupRunRow(
            kind = it[BackupRunsTable.kind],
            status = it[BackupRunsTable.status],
            finishedAt = it[BackupRunsTable.finishedAt],
            sizeBytes = it[BackupRunsTable.sizeBytes],
            diskFreePercent = it[BackupRunsTable.diskFreePercent]?.toInt(),
        )
    }
}
