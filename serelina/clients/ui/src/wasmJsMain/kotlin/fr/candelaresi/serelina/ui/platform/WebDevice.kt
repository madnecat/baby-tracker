@file:OptIn(ExperimentalWasmJsInterop::class)

package fr.candelaresi.serelina.ui.platform

private fun hasShareSheet(): Boolean = js("typeof navigator.share === 'function'")

private fun shareSheet(url: String): Unit = js("{ navigator.share({ url }).catch(() => {}); }")

private fun copy(text: String): Unit = js("{ navigator.clipboard.writeText(text); }")

private fun readItem(key: String): String? = js("localStorage.getItem(key)")

private fun writeItem(key: String, value: String): Unit = js("{ localStorage.setItem(key, value); }")

/** L'adresse de la page, puis son jeton effacé : il ne doit rester ni dans la barre d'adresse, ni dans l'historique. */
private fun takeAddress(): String = js(
    """{
        const address = window.location.href;
        if (window.location.hash) history.replaceState(null, '', '/');
        return address;
    }""",
)

/** Le navigateur n'ouvre pas la messagerie, et ne lit pas de QR code de façon fiable : l'app fait sans. */
internal object WebDevice : Device {
    override val canOpenMail = false
    override fun openMail() = Unit
    override val canScan = false
    override suspend fun scanQrCode(): ScanResult = ScanResult.Unavailable
    override val canShare get() = hasShareSheet()
    override fun share(text: String) = if (canShare) shareSheet(text) else copy(text)
}

internal object WebSettings : LocalSettings {
    override fun read(key: String): String? = readItem(key)
    override fun write(key: String, value: String) = writeItem(key, value)
}

internal fun openedAddress(): String = takeAddress()
