package fr.candelaresi.serelina.ui.platform

internal class MemorySettings : LocalSettings {
    private val values = mutableMapOf<String, String>()
    override fun read(key: String) = values[key]
    override fun write(key: String, value: String) {
        values[key] = value
    }
}

internal class FakeDevice(override val canShare: Boolean = true, private val scanned: ScanResult = ScanResult.Cancelled) : Device {
    val shared = mutableListOf<String>()
    override val canOpenMail = true
    override fun openMail() = Unit
    override val canScan = true
    override suspend fun scanQrCode() = scanned
    override fun share(text: String) {
        shared += text
    }
}
