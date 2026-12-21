package fr.candelaresi.serelina.app.export

import io.ktor.http.ContentType
import java.io.OutputStream
import java.util.zip.GZIPInputStream

/** Les deux formats de H6.8. Le CSV est un ZIP : un tableau par sujet, chacun s'ouvre dans un tableur. */
enum class ExportFormat(val code: String, val extension: String, val contentType: ContentType) {
    CSV("csv", "zip", ContentType.Application.Zip),
    JSON("json", "json", ContentType.Application.Json),
    ;

    companion object {
        fun parse(raw: String?): ExportFormat? = entries.firstOrNull { it.code == raw }
    }
}

/**
 * Le fichier prêt à télécharger, gardé compressé en mémoire le temps de l'envoi (un téléphone lent peut le
 * garder longtemps) : le ZIP l'est déjà, le JSON l'est en gzip. Il contient des données de santé : [toString]
 * n'en montre rien.
 */
class ExportFile(val name: String, val format: ExportFormat, private val packed: ByteArray) {
    /** Le fichier tel que le client le reçoit. */
    fun writeTo(out: OutputStream) {
        when (format) {
            ExportFormat.CSV -> out.write(packed)
            ExportFormat.JSON -> GZIPInputStream(packed.inputStream()).use { it.copyTo(out) }
        }
    }

    override fun toString(): String = "ExportFile(format=$format)"
}
