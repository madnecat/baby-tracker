package fr.candelaresi.serelina.app.export

import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.HouseholdExport
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import java.time.Clock
import java.time.Instant

/**
 * L'export du foyer (B-113, H6.8, H6.11) : `GET /households/{h}/export`, pour les parents, à tout moment. Tout ce
 * que le foyer a noté, y compris ce que les écrans cachent. Lu dans une transaction, mis en fichier après : la
 * base n'attend pas pendant l'écriture.
 */
class ExportService(private val access: HouseholdAccess, private val clock: Clock) {
    fun export(accountId: AccountId, rawHouseholdId: String?, rawFormat: String?): ExportFile {
        val format = ExportFormat.parse(rawFormat) ?: invalid("format", "Format must be csv or json")
        val now = Instant.now(clock)
        val (household, data) = access.inParentHousehold(accountId, rawHouseholdId) { id -> id to householdExport(id, accountId, now) }
        val bytes = when (format) {
            ExportFormat.JSON -> ApiJson.encodeToString(HouseholdExport.serializer(), data).toByteArray()
            ExportFormat.CSV -> zipOf(csvTables(data), CsvStyle.forLanguage(data.account.language))
        }
        AppLog.info(LogEvent.HOUSEHOLD_EXPORTED, LogField.HOUSEHOLD_ID to household.value)
        val day = HouseholdTimezone.trusted(data.household.timezone).today(now)
        return ExportFile("serelina-$day.${format.extension}", format, bytes)
    }
}
