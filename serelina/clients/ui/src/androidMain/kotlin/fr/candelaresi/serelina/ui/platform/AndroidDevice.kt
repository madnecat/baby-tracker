package fr.candelaresi.serelina.ui.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Dans le cache de l'app. Le même nom que dans `shared_files.xml`. */
private const val SHARED_FOLDER = "shared"

/** [context] : celui de l'app, d'où `FLAG_ACTIVITY_NEW_TASK` sur tout ce qu'il ouvre. */
internal class AndroidDevice(private val context: Context) : Device {
    /** Le sélecteur d'Android, qui montre les messageries installées, ou ouvre la seule. Il dit s'il n'y en a aucune. */
    private val mailChooser = MailApp("Android") {
        choose(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL))
    }

    override fun mailApps() = listOf(mailChooser)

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

    override fun share(text: String) =
        choose(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text))

    /** Prêté à l'app choisie par un `FileProvider` : elle n'a pas accès à nos fichiers. Le précédent est effacé. */
    override fun shareFile(file: DeviceFile): Boolean {
        forgetSharedFile()
        val copy = File(sharedFolder, file.name)
        try {
            sharedFolder.mkdirs()
            copy.writeBytes(file.content)
        } catch (_: IOException) {
            return false
        }
        val address = FileProvider.getUriForFile(context, "${context.packageName}.files", copy)
        choose(
            Intent(Intent.ACTION_SEND).setType(file.mimeType).putExtra(Intent.EXTRA_STREAM, address)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                // Sans lui, le sélecteur lui-même n'aurait pas le droit de lire le fichier.
                .apply { clipData = ClipData.newRawUri(null, address) },
        )
        return true
    }

    override fun forgetSharedFile() {
        sharedFolder.deleteRecursively()
    }

    private val sharedFolder get() = File(context.cacheDir, SHARED_FOLDER)

    override val model get() = "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}"

    override fun copy(text: String) =
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(null, text))

    /** Android n'a pas de réglage à part : « Supprimer les animations » met leur durée à zéro. */
    override val reducedMotion get() = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    private fun choose(intent: Intent) =
        context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

internal class AndroidSettings(context: Context) : LocalSettings {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override fun read(key: String): String? = preferences.getString(key, null)

    override fun write(key: String, value: String) = preferences.edit().putString(key, value).apply()
}
