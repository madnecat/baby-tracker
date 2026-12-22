package fr.candelaresi.serelina.legacy

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

// Lire les valeurs de la 0.20 : instants, dates et champs de `details`. Un format inattendu refuse la ligne : on ne
// devine jamais (migration-0.20.md, « Instants »).

private val SQLITE_DATETIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")

/** Un instant écrit par l'app (`2026-09-20T08:00:00.000Z`) ou par SQLite (`2026-09-20 08:00:00`, en UTC). */
internal fun legacyInstant(raw: String, column: String): Instant = try {
    when {
        raw.endsWith("Z") -> Instant.parse(raw)
        else -> LocalDateTime.parse(raw, SQLITE_DATETIME).toInstant(ZoneOffset.UTC)
    }
} catch (_: DateTimeParseException) {
    reject("$column : date ou heure illisible")
}

/** Une date `AAAA-MM-JJ`. */
internal fun legacyDate(raw: String, column: String): LocalDate = try {
    LocalDate.parse(raw)
} catch (_: DateTimeParseException) {
    reject("$column : date illisible")
}

/** Un texte libre : sans espaces autour ni caractère de contrôle (remplacé par une espace) ; vide : absent. */
internal fun cleanLine(raw: String?): String? =
    raw?.map { if (it.isISOControl()) ' ' else it }?.joinToString("")?.trim()?.takeIf { it.isNotEmpty() }

/** Une note de plusieurs lignes : comme [cleanLine], en gardant les retours à la ligne ; refusée au-delà de [max] caractères. */
internal fun cleanNote(raw: String?, max: Int): String? {
    val lines = raw?.replace("\r\n", "\n") ?: return null
    val note = lines.map { if (it.isISOControl() && it != '\n') ' ' else it }.joinToString("").trim()
    if (codePoints(note) > max) reject("notes : plus de $max caractères")
    return note.takeIf { it.isNotEmpty() }
}

internal fun codePoints(text: String): Int = text.codePointCount(0, text.length)

/** Arrondi au plus proche (0,5 vers le haut), borné loin au-delà de toute valeur permise. */
internal fun BigDecimal.rounded(): Int = setScale(0, RoundingMode.HALF_UP).min(BigDecimal(ROUNDED_MAX)).max(BigDecimal(-ROUNDED_MAX)).toInt()

private const val ROUNDED_MAX = 1_000_000_000

/** Le champ `details` d'une saisie de la 0.20 : du JSON écrit par le navigateur, que le serveur ne vérifiait pas. */
internal class LegacyDetails(raw: String) {
    val json: JsonObject = try {
        Json.parseToJsonElement(raw) as? JsonObject
    } catch (_: SerializationException) {
        null
    } ?: reject("details : illisible")

    private fun value(key: String): JsonPrimitive? = when (val value = json[key]) {
        null, JsonNull -> null
        is JsonPrimitive -> value
        else -> reject("details.$key : format inattendu")
    }

    fun text(key: String): String? = value(key)?.content

    fun number(key: String): BigDecimal? = value(key)?.let { it.content.toBigDecimalOrNull() ?: reject("details.$key : ce n'est pas un nombre") }

    fun flag(key: String): Boolean = when (value(key)?.content) {
        null, "false" -> false
        "true" -> true
        else -> reject("details.$key : format inattendu")
    }
}
