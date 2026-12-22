package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import fr.candelaresi.serelina.persistence.Database
import fr.candelaresi.serelina.persistence.account.findAccountByEmail
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import java.time.Clock
import java.time.Instant

/** Ce qui a été écrit (ou l'aurait été, en essai) : des nombres et l'identifiant du foyer v1.0, rien d'autre. */
class ImportReport(
    val household: HouseholdId,
    val timezone: HouseholdTimezone,
    val counts: ImportCounts,
    val parents: Int,
    val hasChild: Boolean,
    val momEvents: Int,
    val medications: Int,
    val archivedMedications: Int,
    val tolerances: Map<Tolerance, Int>,
    val milestonesLeft: Int,
)

sealed interface ImportResult {
    class Done(val report: ImportReport) : ImportResult

    class Refused(val problems: List<Problem>) : ImportResult
}

/** Les nombres relus dans la v1.0 ne sont pas ceux de la 0.20 : un défaut de l'import, rien n'est gardé. */
class CountMismatch : IllegalStateException("counts differ after the import")

/**
 * Importe un foyer de la 0.20 dans la v1.0 (B-117, migration-0.20.md) : tout dans une seule transaction, ou rien.
 * Avec `save = false` (essai), tout est écrit et recompté pour de vrai, puis annulé.
 *
 * Le compte PostgreSQL est celui de l'app, soumis à la règle par ligne : l'import ne peut écrire que dans le foyer
 * qu'il vient de créer.
 */
class LegacyImport(private val database: Database, private val clock: Clock) {
    fun run(legacy: LegacyHousehold, mapping: ParentMapping, save: Boolean): ImportResult {
        val now = Instant.now(clock)
        val converted = when (val result = convertHousehold(legacy, ImportRequest(mapping, now))) {
            is ConversionResult.Refused -> return ImportResult.Refused(result.problems)
            is ConversionResult.Ready -> result.household
        }
        return database.central {
            // Une erreur SQL ne se corrige pas en recommençant : pas de nouvel essai d'Exposed.
            maxAttempts = 1
            val taken = takenAddresses(converted)
            if (taken.isNotEmpty()) return@central ImportResult.Refused(taken)
            val household = writeHousehold(converted, now)
            val counts = importedCounts(household)
            if (counts != legacy.counts()) throw CountMismatch()
            val report = report(household, counts, converted, legacy.milestones)
            if (!save) rollback()
            ImportResult.Done(report)
        }
    }

    /** Une adresse qui a déjà un compte v1.0 : aussi ce qui arrête une relance après un import réussi. */
    private fun JdbcTransaction.takenAddresses(converted: ConvertedHousehold): List<Problem> = converted.parents.mapNotNull { parent ->
        findAccountByEmail(parent.account.email)?.let {
            Problem(LegacyTable.USERS, parent.legacyId, "l'adresse de ce parent a déjà un compte v1.0 (foyer déjà importé, ou inscription de sa part)")
        }
    }

    private fun report(household: HouseholdId, counts: ImportCounts, converted: ConvertedHousehold, milestones: Int) = ImportReport(
        household = household,
        timezone = converted.timezone,
        counts = counts,
        parents = converted.parents.size,
        hasChild = converted.child != null,
        momEvents = converted.events.count { it.event.personId == converted.mom?.person },
        medications = converted.medications.size,
        archivedMedications = converted.medications.count { it.archivedAt != null },
        tolerances = converted.tolerances,
        milestonesLeft = milestones,
    )
}
