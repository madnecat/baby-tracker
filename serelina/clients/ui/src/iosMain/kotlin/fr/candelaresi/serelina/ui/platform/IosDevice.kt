package fr.candelaresi.serelina.ui.platform

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import kotlin.coroutines.resume
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.toKString
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.writeToURL
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIModalPresentationFullScreen
import platform.UIKit.UIPasteboard
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.popoverPresentationController
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.posix.uname
import platform.posix.utsname

@OptIn(ExperimentalForeignApi::class)
internal class IosDevice : Device {
    override fun mailApps() = installedMailApps()

    override val canScan = true

    override suspend fun scanQrCode(): ScanResult {
        if (!cameraAllowed()) return ScanResult.Unavailable
        val screen = topScreen() ?: return ScanResult.Unavailable
        return suspendCancellableCoroutine { continuation ->
            val scanner = QrScannerController { continuation.resume(it) }
            scanner.modalPresentationStyle = UIModalPresentationFullScreen
            screen.presentViewController(scanner, animated = true, completion = null)
        }
    }

    override val canShare = true

    override fun share(text: String) = present(text)

    /** Le fichier passe par le dossier temporaire : sans adresse, il partirait sans nom. Effacé quand la feuille se ferme. */
    override fun shareFile(file: DeviceFile): Boolean {
        forgetSharedFile()
        NSFileManager.defaultManager.createDirectoryAtURL(sharedFolder, true, null, null)
        val address = sharedFolder.URLByAppendingPathComponent(file.name) ?: return false
        if (!file.content.toData().writeToURL(address, atomically = true)) return false
        present(address, onClosed = ::forgetSharedFile)
        return true
    }

    override fun forgetSharedFile() {
        NSFileManager.defaultManager.removeItemAtURL(sharedFolder, null)
    }

    private val sharedFolder get() = NSURL.fileURLWithPath(NSTemporaryDirectory() + "partage", isDirectory = true)

    private fun present(item: Any, onClosed: () -> Unit = {}) {
        val screen = topScreen() ?: return onClosed()
        val sheet = UIActivityViewController(listOf(item), null)
        sheet.completionWithItemsHandler = { activity, completed, _, _ ->
            // Une app choisie puis annulée ramène à la feuille, encore ouverte.
            if (completed || activity == null) onClosed()
        }
        // Sur iPad, la feuille est une bulle, qui doit partir de quelque part : sans ces lignes, l'app s'arrête.
        sheet.popoverPresentationController?.apply {
            sourceView = screen.view
            sourceRect = screen.view.bounds.useContents { CGRectMake(size.width / 2, size.height * 0.8, 1.0, 1.0) }
        }
        screen.presentViewController(sheet, animated = true, completion = null)
    }

    override fun copy(text: String) {
        UIPasteboard.generalPasteboard.string = text
    }

    override val reducedMotion get() = UIAccessibilityIsReduceMotionEnabled()

    override val model get() = "${machine()}, iOS ${UIDevice.currentDevice.systemVersion}"
}

/** « iPhone16,1 » : `UIDevice` ne dirait que « iPhone ». */
@OptIn(ExperimentalForeignApi::class)
private fun machine(): String = memScoped {
    val system = alloc<utsname>()
    uname(system.ptr)
    system.machine.toKString()
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun ByteArray.toData(): NSData = if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

/** L'écran affiché, sur lequel en présenter un autre. */
private fun topScreen(): UIViewController? {
    val scene = UIApplication.sharedApplication.connectedScenes.firstNotNullOfOrNull { it as? UIWindowScene }
    var screen = scene?.windows?.firstNotNullOfOrNull { (it as? UIWindow)?.rootViewController }
    while (true) screen = screen?.presentedViewController ?: return screen
}

/** iOS pose la question la première fois seulement ; ensuite, la réponse se change dans ses Réglages. */
private suspend fun cameraAllowed(): Boolean = suspendCancellableCoroutine { continuation ->
    AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { allowed ->
        dispatch_async(dispatch_get_main_queue()) { continuation.resume(allowed) }
    }
}

internal class IosSettings : LocalSettings {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun read(key: String): String? = defaults.stringForKey(key)

    override fun write(key: String, value: String) = defaults.setObject(value, key)
}
