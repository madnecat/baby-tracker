package fr.candelaresi.serelina.app.export

import java.io.OutputStream
import java.math.BigDecimal
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// Écrire des tableaux en CSV (RFC 4180) dans un ZIP. Aucune connaissance de Serelina ici : le contenu vient de `CsvTables`.

/** Un tableau : [name] sans extension, les titres de colonnes, les lignes (texte, nombre, booléen ou `null`). */
internal class CsvTable(val name: String, val columns: List<String>, val rows: Sequence<List<Any?>>)

/**
 * Ce qu'un tableur attend selon la langue du compte : en français, Excel sépare les colonnes par `;` et lit
 * « 2,5 » (il prendrait « 2.5 » pour le 2 mai) ; en anglais, `,` et « 2.5 ».
 */
internal enum class CsvStyle(val separator: Char, val decimalMark: Char) {
    FRENCH(';', ','),
    ENGLISH(',', '.'),
    ;

    companion object {
        fun forLanguage(language: String): CsvStyle = if (language == "fr") FRENCH else ENGLISH
    }
}

/** Un ZIP avec un fichier `<name>.csv` par tableau, écrit ligne par ligne dans [out]. */
internal fun writeZip(tables: List<CsvTable>, style: CsvStyle, out: OutputStream) {
    ZipOutputStream(out).use { zip ->
        val writer = zip.bufferedWriter()
        for (table in tables) {
            zip.putNextEntry(ZipEntry("${table.name}.csv"))
            writeCsv(table, style, writer)
            writer.flush()
            zip.closeEntry()
        }
    }
}

/** Le tableau en texte. Il commence par la marque UTF-8 : sans elle, Excel affiche mal les accents. */
internal fun writeCsv(table: CsvTable, style: CsvStyle, out: Appendable) {
    out.append('\uFEFF')
    for (row in sequenceOf<List<Any?>>(table.columns) + table.rows) {
        row.joinTo(out, style.separator.toString()) { cell(it, style) }
        out.append("\r\n")
    }
}

private fun cell(value: Any?, style: CsvStyle): String = when (value) {
    null -> ""
    is BigDecimal -> value.toPlainString().replace('.', style.decimalMark).let { if (style.separator in it) "\"$it\"" else it }
    is String -> textCell(value, style)
    else -> value.toString()
}

/**
 * Un texte tapé par quelqu'un. S'il commence comme une formule (`=`, `+`, `-`, `@`), une apostrophe est mise
 * devant : un tableur l'exécuterait sinon à l'ouverture (« injection CSV »). De même après un `;`, une `,` ou un
 * retour à la ligne : un tableur réglé sur l'autre séparateur y commencerait une nouvelle cellule.
 */
private fun textCell(text: String, style: CsvStyle): String {
    val safe = text.replace(FORMULA_START) { it.groupValues[1] + "'" + it.groupValues[2] }
    val quoted = safe.any { it == style.separator || it == '"' || it == '\n' || it == '\r' }
    return if (quoted) "\"${safe.replace("\"", "\"\"")}\"" else safe
}

private val FORMULA_START = Regex("(^[\\t\\r]*|[;,\\t\\r\\n])([=+\\-@])")
