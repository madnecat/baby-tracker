package fr.candelaresi.serelina.ui.showcase

import fr.candelaresi.serelina.ui.platform.Device
import fr.candelaresi.serelina.ui.platform.DeviceFile
import fr.candelaresi.serelina.ui.platform.MailApp
import fr.candelaresi.serelina.ui.platform.ScanResult

/** Rien ne sort de la page de démonstration. */
internal object SampleDevice : Device {
    override fun mailApps(): List<MailApp> = emptyList()
    override val canScan = false
    override suspend fun scanQrCode(): ScanResult = ScanResult.Cancelled
    override val canShare = false
    override fun share(text: String) = Unit
    override fun copy(text: String) = Unit
    override fun shareFile(file: DeviceFile) = Unit
    override val model = "exemple"
    override val reducedMotion = false
}
