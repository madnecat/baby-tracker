package fr.candelaresi.serelina.ui.platform

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.requestAccessForMediaType
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIModalPresentationFullScreen
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.popoverPresentationController
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/** L'app Mail. Le même début d'adresse est déclaré dans Info.plist, sans quoi iOS répond toujours non. */
private const val MAIL_APP = "message://"

@OptIn(ExperimentalForeignApi::class)
internal class IosDevice : Device {
    private val mail = NSURL(string = MAIL_APP)

    override val canOpenMail get() = UIApplication.sharedApplication.canOpenURL(mail)

    override fun openMail() = UIApplication.sharedApplication.openURL(mail, emptyMap<Any?, Any>(), null)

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

    override fun share(text: String) {
        val screen = topScreen() ?: return
        val sheet = UIActivityViewController(listOf(text), null)
        // Sur iPad, la feuille est une bulle, qui doit partir de quelque part : sans ces lignes, l'app s'arrête.
        sheet.popoverPresentationController?.apply {
            sourceView = screen.view
            sourceRect = screen.view.bounds.useContents { CGRectMake(size.width / 2, size.height * 0.8, 1.0, 1.0) }
        }
        screen.presentViewController(sheet, animated = true, completion = null)
    }
}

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
