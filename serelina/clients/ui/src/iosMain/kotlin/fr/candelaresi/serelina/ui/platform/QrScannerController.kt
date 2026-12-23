package fr.candelaresi.serelina.ui.platform

import kotlinx.cinterop.ExperimentalForeignApi
import platform.AVFoundation.AVCaptureConnection
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceInput
import platform.AVFoundation.AVCaptureMetadataOutput
import platform.AVFoundation.AVCaptureMetadataOutputObjectsDelegateProtocol
import platform.AVFoundation.AVCaptureOutput
import platform.AVFoundation.AVCaptureSession
import platform.AVFoundation.AVCaptureVideoPreviewLayer
import platform.AVFoundation.AVLayerVideoGravityResizeAspectFill
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataMachineReadableCodeObject
import platform.AVFoundation.AVMetadataObjectTypeQRCode
import platform.UIKit.NSLayoutConstraint
import platform.UIKit.UIAction
import platform.UIKit.UIButton
import platform.UIKit.UIButtonTypeClose
import platform.UIKit.UIColor
import platform.UIKit.UIControlEventTouchUpInside
import platform.UIKit.UIInterfaceOrientationUnknown
import platform.UIKit.UIViewController
import platform.UIKit.heightAnchor
import platform.UIKit.safeAreaLayoutGuide
import platform.UIKit.topAnchor
import platform.UIKit.trailingAnchor
import platform.UIKit.translatesAutoresizingMaskIntoConstraints
import platform.UIKit.widthAnchor
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_queue_create

/**
 * L'appareil photo en plein écran, jusqu'au premier QR code lu ou à la croix. Compose n'a pas d'appareil photo : cet écran
 * est fait des composants d'iOS.
 *
 * [onResult] est appelé une seule fois, quand l'écran est refermé.
 */
@OptIn(ExperimentalForeignApi::class)
internal class QrScannerController(private val onResult: (ScanResult) -> Unit) :
    UIViewController(nibName = null, bundle = null), AVCaptureMetadataOutputObjectsDelegateProtocol {
    private val session = AVCaptureSession()
    private val preview = AVCaptureVideoPreviewLayer(session = session)
    private var finished = false

    /** `startRunning` et `stopRunning` bloquent un instant : jamais sur le fil de l'affichage, et toujours dans l'ordre. */
    private val queue = dispatch_queue_create("serelina.scanner", null)

    override fun viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor.blackColor
        preview.videoGravity = AVLayerVideoGravityResizeAspectFill
        view.layer.addSublayer(preview)
        addCloseButton()
    }

    override fun viewDidLayoutSubviews() {
        super.viewDidLayoutSubviews()
        preview.frame = view.bounds
        turnPreview()
    }

    override fun viewDidAppear(animated: Boolean) {
        super.viewDidAppear(animated)
        if (!connectCamera()) return finish(ScanResult.Unavailable)
        turnPreview()
        dispatch_async(queue) { session.startRunning() }
    }

    /** L'iPad se tourne, pas l'image de l'appareil photo. Les deux énumérations d'iOS ont les mêmes valeurs. */
    private fun turnPreview() {
        val orientation = view.window?.windowScene?.interfaceOrientation ?: return
        if (orientation != UIInterfaceOrientationUnknown) preview.connection?.videoOrientation = orientation
    }

    private fun connectCamera(): Boolean {
        val camera = AVCaptureDevice.defaultDeviceWithMediaType(AVMediaTypeVideo) ?: return false
        val input = AVCaptureDeviceInput.deviceInputWithDevice(camera, null) ?: return false
        val output = AVCaptureMetadataOutput()
        if (!session.canAddInput(input) || !session.canAddOutput(output)) return false
        session.addInput(input)
        session.addOutput(output)
        output.setMetadataObjectsDelegate(this, dispatch_get_main_queue())
        // Après `addOutput` : avant, la liste des types possibles est vide et iOS lève une exception.
        output.metadataObjectTypes = listOf(AVMetadataObjectTypeQRCode)
        return true
    }

    override fun captureOutput(output: AVCaptureOutput, didOutputMetadataObjects: List<*>, fromConnection: AVCaptureConnection) {
        val text = didOutputMetadataObjects.firstNotNullOfOrNull { (it as? AVMetadataMachineReadableCodeObject)?.stringValue }
        if (text != null) finish(ScanResult.Found(text))
    }

    private fun addCloseButton() {
        // `Close` : iOS dessine la croix et la nomme lui-même pour le lecteur d'écran.
        val button = UIButton.buttonWithType(UIButtonTypeClose)
        button.addAction(UIAction.actionWithHandler { finish(ScanResult.Cancelled) }, UIControlEventTouchUpInside)
        button.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(button)
        val safe = view.safeAreaLayoutGuide
        NSLayoutConstraint.activateConstraints(
            listOf(
                button.topAnchor.constraintEqualToAnchor(safe.topAnchor, 16.0),
                button.trailingAnchor.constraintEqualToAnchor(safe.trailingAnchor, -16.0),
                button.widthAnchor.constraintEqualToConstant(48.0),
                button.heightAnchor.constraintEqualToConstant(48.0),
            ),
        )
    }

    private fun finish(result: ScanResult) {
        if (finished) return
        finished = true
        dispatch_async(queue) { session.stopRunning() }
        dismissViewControllerAnimated(true) { onResult(result) }
    }
}
