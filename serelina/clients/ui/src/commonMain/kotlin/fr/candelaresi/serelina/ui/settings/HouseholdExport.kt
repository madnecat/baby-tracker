package fr.candelaresi.serelina.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.platform.DeviceFile
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json

/** Tout le foyer dans un fichier. [format] : celui qu'on prépare. */
internal interface HouseholdExport : Sending<DeviceFile> {
    val format: ExportFormat?

    fun export(format: ExportFormat)
}

internal enum class ExportFormat(val code: String, val extension: String, val mimeType: String) {
    Csv("csv", "zip", "application/zip"),
    Json("json", "json", "application/json"),
    ;

    /** [content], au nom du jour. [today] : la date au foyer, comme dans le nom que donne le serveur. */
    fun file(today: LocalDate, content: ByteArray) = DeviceFile("serelina-$today.$extension", mimeType, content)
}

/** [today] : la date au foyer. */
internal class HouseholdExportModel(private val api: SerelinaApi, private val householdId: String, private val today: () -> LocalDate) :
    FormModel<DeviceFile>(), HouseholdExport {
    override var format by mutableStateOf<ExportFormat?>(null)
        private set

    override val resumes = true

    override fun export(format: ExportFormat) {
        if (sending) return
        this.format = format
        send { api.export(householdId, format.code).map { format.file(today(), it) } }
    }
}
