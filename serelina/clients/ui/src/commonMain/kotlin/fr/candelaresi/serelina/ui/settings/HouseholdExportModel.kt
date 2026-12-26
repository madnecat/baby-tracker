package fr.candelaresi.serelina.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.platform.DeviceFile
import kotlinx.datetime.LocalDate

/** [today] : la date au foyer, comme dans le nom du fichier que donne le serveur. */
internal class HouseholdExportModel(private val api: SerelinaApi, private val householdId: String, private val today: () -> LocalDate) :
    FormModel<DeviceFile>(), HouseholdExport {
    override var format by mutableStateOf<ExportFormat?>(null)
        private set

    override fun export(format: ExportFormat) {
        if (sending) return
        this.format = format
        send { api.export(householdId, format.code).map { DeviceFile("serelina-${today()}.${format.extension}", format.mimeType, it) } }
    }
}
