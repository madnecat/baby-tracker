package fr.candelaresi.serelina.ui.platform

internal class MemorySettings : LocalSettings {
    private val values = mutableMapOf<String, String>()
    override fun read(key: String) = values[key]
    override fun write(key: String, value: String) {
        values[key] = value
    }
}

internal class FakeDevice(
    override val canShare: Boolean = true,
    private val scanned: ScanResult = ScanResult.Cancelled,
    mailApps: List<String> = listOf("Mail"),
) : Device {
    val shared = mutableListOf<String>()
    val copied = mutableListOf<String>()
    val openedMailApps = mutableListOf<String>()
    private val installed = mailApps.map { MailApp(it) { openedMailApps += it } }

    override fun mailApps() = installed
    override val canScan = true
    override val reducedMotion = false
    override suspend fun scanQrCode() = scanned
    override fun share(text: String) {
        shared += text
    }
    override fun copy(text: String) {
        copied += text
    }
    override fun shareFile(file: DeviceFile) = true
    override val model = "iPhone"
}
