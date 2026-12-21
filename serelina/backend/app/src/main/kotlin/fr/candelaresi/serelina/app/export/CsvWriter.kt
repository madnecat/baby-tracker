package fr.candelaresi.serelina.app.export

import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// Écrire des tableaux en CSV (RFC 4180) dans un ZIP. Aucune connaissance de Serelina ici : le contenu vient de `CsvTables`.

/** Un tableau : [name] sans extension, les titres de colonnes, les lignes (texte, nombre, booléen ou `null`). */
internal class CsvTable(val name: String, val columns: List<String>, val rows: List<List<Any?>>)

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

/** Un fichier `<name>.csv` par tableau. */
internal fun zipOf(tables: List<CsvTable>, style: CsvStyle): ByteArray {
    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        for (table in tables) {
            zip.putNextEntry(ZipEntry("${table.name}.csv"))
            zip.write(csvOf(table, style).toByteArray())
            zip.closeEntry()
        }
    }
    return out.toByteArray()
}

/** Le tableau en texte. Il commence par la marque UTF-8 : sans elle, Excel affiche mal les accents. */
internal fun csvOf(table: CsvTable, style: CsvStyle): String = buildString {
    append('\uFEFF')
    for (row in listOf(table.columns) + table.rows) {
        row.joinTo(this, style.separator.toString()) { cell(it, style) }
        append("\r\n")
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
 * devant : un tableur l'exécuterait sinon à l'ouverture (« injection CSV »).
 */
private fun textCell(text: String, style: CsvStyle): String {
    val safe = if (text.firstOrNull() in FORMULA_STARTS) "'$text" else text
    val quoted = safe.any { it == style.separator || it == '"' || it == '\n' || it == '\r' }
    return if (quoted) "\"${safe.replace("\"", "\"\"")}\"" else safe
}

private val FORMULA_STARTS = setOf('=', '+', '-', '@', '\t', '\r')
