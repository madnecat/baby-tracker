package fr.candelaresi.serelina.app.export

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals

/** L'écriture CSV : séparateurs selon la langue, guillemets, formules neutralisées. */
class CsvWriterTest {
    private fun csvOf(table: CsvTable, style: CsvStyle) = buildString { writeCsv(table, style, this) }

    private fun line(style: CsvStyle, vararg row: Any?) =
        csvOf(CsvTable("t", listOf("a"), sequenceOf(row.toList())), style).removePrefix("\uFEFF").split("\r\n")[1]

    @Test
    fun `en francais point-virgule et virgule decimale, en anglais virgule et point`() {
        val row = arrayOf<Any?>(BigDecimal("37.8"), true, 12, null, "Léa")
        assertEquals("37,8;true;12;;Léa", line(CsvStyle.forLanguage("fr"), *row))
        assertEquals("37.8,true,12,,Léa", line(CsvStyle.forLanguage("en"), *row))
    }

    @Test
    fun `guillemets autour d'un separateur, d'un guillemet ou d'un retour a la ligne`() {
        assertEquals("\"a;b\"", line(CsvStyle.FRENCH, "a;b"))
        assertEquals("a;b", line(CsvStyle.ENGLISH, "a;b"))
        assertEquals("\"dit \"\"oui\"\"\"", line(CsvStyle.FRENCH, "dit \"oui\""))
        assertEquals("\"a\nb\"", line(CsvStyle.FRENCH, "a\nb"))
    }

    @Test
    fun `un texte qui ressemble a une formule n'est pas execute, un nombre negatif reste un nombre`() {
        for (start in listOf("=", "+", "-", "@")) assertEquals("'${start}1", line(CsvStyle.FRENCH, "${start}1"))
        // Un tableur réglé sur l'autre séparateur couperait ici.
        assertEquals("parc;'=1+1", line(CsvStyle.ENGLISH, "parc;=1+1"))
        assertEquals("parc,'=1+1", line(CsvStyle.FRENCH, "parc,=1+1"))
        assertEquals("a - b", line(CsvStyle.FRENCH, "a - b"))
        assertEquals("-1,5", line(CsvStyle.FRENCH, BigDecimal("-1.5")))
    }

    @Test
    fun `le fichier commence par la marque UTF-8 et les titres`() {
        assertEquals("\uFEFFa,b\r\n1,2\r\n", csvOf(CsvTable("t", listOf("a", "b"), sequenceOf(listOf(1, 2))), CsvStyle.ENGLISH))
    }
}
