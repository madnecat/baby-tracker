package fr.candelaresi.serelina.app.export

/** Les deux formats de H6.8. Le CSV est un ZIP : un tableau par sujet, chacun s'ouvre dans un tableur. */
enum class ExportFormat(val code: String, val extension: String) {
    CSV("csv", "zip"),
    JSON("json", "json"),
    ;

    companion object {
        fun parse(raw: String?): ExportFormat? = entries.firstOrNull { it.code == raw }
    }
}

/** Le fichier prêt à télécharger. Il contient des données de santé : [toString] n'en montre rien. */
class ExportFile(val name: String, val format: ExportFormat, val bytes: ByteArray) {
    override fun toString(): String = "ExportFile(format=$format)"
}
