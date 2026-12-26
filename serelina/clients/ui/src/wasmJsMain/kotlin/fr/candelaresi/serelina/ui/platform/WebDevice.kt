@file:OptIn(ExperimentalWasmJsInterop::class)

package fr.candelaresi.serelina.ui.platform

import kotlin.io.encoding.Base64

private fun hasShareSheet(): Boolean = js("typeof navigator.share === 'function'")

private fun shareSheet(text: String): Unit = js("{ navigator.share({ text }).catch(() => {}); }")

private fun copyText(text: String): Unit = js("{ navigator.clipboard.writeText(text); }")

/** Le contenu passe en texte (base 64) : Kotlin et le navigateur ne partagent pas leur mémoire. */
private fun download(name: String, type: String, base64: String): Unit = js(
    """{
        const bytes = Uint8Array.from(atob(base64), c => c.charCodeAt(0));
        const address = URL.createObjectURL(new Blob([bytes], { type }));
        const link = document.createElement('a');
        link.href = address;
        link.download = name;
        link.click();
        setTimeout(() => URL.revokeObjectURL(address), 60000);
    }""",
)

private fun userAgent(): String = js("navigator.userAgent")

private fun prefersReducedMotion(): Boolean = js("window.matchMedia('(prefers-reduced-motion: reduce)').matches")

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
    override fun mailApps() = emptyList<MailApp>()
    override val canScan = false
    override suspend fun scanQrCode(): ScanResult = ScanResult.Unavailable
    override val canShare get() = hasShareSheet()
    override fun share(text: String) = shareSheet(text)
    override fun copy(text: String) = copyText(text)
    override fun shareFile(file: DeviceFile): Boolean {
        download(file.name, file.mimeType, Base64.encode(file.content))
        return true
    }
    override val model get() = userAgent()
    override val reducedMotion get() = prefersReducedMotion()
}

internal object WebSettings : LocalSettings {
    override fun read(key: String): String? = readItem(key)
    override fun write(key: String, value: String) = writeItem(key, value)
}

internal fun openedAddress(): String = takeAddress()
