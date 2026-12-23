package fr.candelaresi.serelina.ui.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** [context] : celui de l'app, d'où `FLAG_ACTIVITY_NEW_TASK` sur tout ce qu'il ouvre. */
internal class AndroidDevice(private val context: Context) : Device {
    private val inbox = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    // Demander s'il y a une messagerie exigerait une déclaration de plus ; un téléphone sans aucune est rare.
    override val canOpenMail = true

    override fun openMail() = open(inbox)

    override val canScan = true

    /** L'écran est celui de Google, sans permission à demander. Au premier usage, Android peut devoir le télécharger. */
    override suspend fun scanQrCode(): ScanResult = suspendCancellableCoroutine { continuation ->
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        GmsBarcodeScanning.getClient(context, options).startScan()
            .addOnSuccessListener { continuation.resume(it.rawValue?.let(ScanResult::Found) ?: ScanResult.Unavailable) }
            .addOnCanceledListener { continuation.resume(ScanResult.Cancelled) }
            .addOnFailureListener { continuation.resume(ScanResult.Unavailable) }
    }

    override val canShare = true

    override fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        open(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun open(intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            // Aucune app pour ça sur ce téléphone.
        }
    }
}

internal class AndroidSettings(context: Context) : LocalSettings {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override fun read(key: String): String? = preferences.getString(key, null)

    override fun write(key: String, value: String) = preferences.edit().putString(key, value).apply()
}
