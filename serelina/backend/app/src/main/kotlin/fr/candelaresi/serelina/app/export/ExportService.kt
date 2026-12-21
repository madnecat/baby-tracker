package fr.candelaresi.serelina.app.export

import fr.candelaresi.serelina.app.auth.AttemptLimiter
import fr.candelaresi.serelina.app.auth.invalid
import fr.candelaresi.serelina.app.household.HouseholdAccess
import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.account.AttemptLimit
import fr.candelaresi.serelina.domain.household.HouseholdTimezone
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.time.Instant
import java.util.concurrent.Semaphore
import java.util.zip.GZIPOutputStream

/**
 * L'export du foyer (B-113, H6.8, H6.11) : `GET /households/{h}/export`, pour les parents, à tout moment. Tout ce
 * que le foyer a noté, y compris ce que les écrans cachent. Lu et compressé au fil de l'eau dans une seule transaction,
 * foyer verrouillé : personne n'y note rien pendant ce temps, le fichier est donc cohérent. L'envoi se fait après.
 */
class ExportService(private val access: HouseholdAccess, private val limiter: AttemptLimiter, private val clock: Clock) {
    /** Un export à la fois : le serveur a peu de mémoire et de connexions à la base. Les autres attendent leur tour. */
    private val slot = Semaphore(1)

    fun export(accountId: AccountId, rawHouseholdId: String?, rawFormat: String?): ExportFile {
        val format = ExportFormat.parse(rawFormat) ?: invalid("format", "Format must be csv or json")
        limiter.take(AttemptLimit.EXPORT_PER_ACCOUNT, accountId.value.toString())
        slot.acquire()
        try {
            return write(accountId, rawHouseholdId, format)
        } finally {
            slot.release()
        }
    }

    private fun write(accountId: AccountId, rawHouseholdId: String?, format: ExportFormat): ExportFile {
        val now = Instant.now(clock)
        val out = ByteArrayOutputStream()
        val (household, timezone) = access.inParentHouseholdLocked(accountId, rawHouseholdId) { id ->
            // Remis à vide : Exposed rejoue le bloc si la base refuse la transaction.
            out.reset()
            val data = exportWithoutEvents(id, accountId, now)
            when (format) {
                ExportFormat.JSON -> GZIPOutputStream(out).use { writeJson(data, exportedEvents(id), it) }
                ExportFormat.CSV -> writeZip(csvTables(data, exportedEvents(id)), CsvStyle.forLanguage(data.account.language), out)
            }
            id to HouseholdTimezone.trusted(data.household.timezone)
        }
        AppLog.info(LogEvent.HOUSEHOLD_EXPORTED, LogField.HOUSEHOLD_ID to household.value)
        return ExportFile("serelina-${timezone.today(now)}.${format.extension}", format, out.toByteArray())
    }
}
