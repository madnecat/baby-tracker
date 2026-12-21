package fr.candelaresi.serelina.domain.event

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import java.math.BigDecimal
import java.time.Instant
import java.time.format.DateTimeParseException

/** Une valeur fermée d'un champ de `details` : [code] est la valeur de l'API et de la base. */
interface DetailCode {
    val code: String
}

/**
 * Lit un objet `details` (ou un de ses sous-objets) champ par champ, strictement : un champ inconnu, un
 * texte à la place d'un nombre, une valeur hors de sa liste répondent `VALIDATION_FAILED` avec le chemin
 * du champ (`details.sides.left`). Le message ne recopie jamais la valeur reçue (logs.md).
 */
internal class DetailsReader(private val json: JsonObject, private val path: String = "details") {
    /** Refuse tout champ hors de [keys]. */
    fun allowOnly(keys: Set<String>) {
        json.keys.firstOrNull { it !in keys }?.let { invalid(field(it), "Unknown field for this type") }
    }

    private fun field(key: String) = "$path.$key"

    private fun primitive(key: String): JsonPrimitive? = when (val value = json[key]) {
        null, JsonNull -> null
        is JsonPrimitive -> value
        else -> invalid(field(key), "Must be a single value")
    }

    fun int(key: String, range: IntRange): Int? {
        val value = primitive(key) ?: return null
        val number = value.takeUnless { it.isString }?.intOrNull ?: invalid(field(key), "Must be a whole number")
        if (number !in range) invalid(field(key), "Must be between ${range.first} and ${range.last}")
        return number
    }

    fun bool(key: String): Boolean? {
        val value = primitive(key) ?: return null
        return value.takeUnless { it.isString }?.booleanOrNull ?: invalid(field(key), "Must be true or false")
    }

    fun decimal(key: String): BigDecimal? {
        val value = primitive(key) ?: return null
        if (value.isString) invalid(field(key), "Must be a number")
        return value.content.toBigDecimalOrNull() ?: invalid(field(key), "Must be a number")
    }

    fun text(key: String): String? {
        val value = primitive(key) ?: return null
        if (!value.isString) invalid(field(key), "Must be a text")
        return value.content
    }

    /** Un texte libre court (lieu d'une sortie, unité) : sans caractère de contrôle, [max] caractères au plus. Vide = absent. */
    fun shortText(key: String, max: Int): String? {
        val value = text(key)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (value.codePointCount(0, value.length) > max) invalid(field(key), "At most $max characters")
        if (value.any { it.isISOControl() }) invalid(field(key), "Contains a control character")
        return value
    }

    fun instant(key: String): Instant? {
        val value = text(key) ?: return null
        return try {
            Instant.parse(value)
        } catch (_: DateTimeParseException) {
            invalid(field(key), "Must be an ISO-8601 instant")
        }
    }

    fun <T : DetailCode> code(key: String, values: List<T>): T? {
        val value = text(key) ?: return null
        return values.firstOrNull { it.code == value } ?: invalid(field(key), "Must be one of ${values.joinToString { it.code }}")
    }

    fun obj(key: String): DetailsReader? = when (val value = json[key]) {
        null, JsonNull -> null
        is JsonObject -> DetailsReader(value, field(key))
        else -> invalid(field(key), "Must be an object")
    }

    fun list(key: String, max: Int): List<DetailsReader> = when (val value = json[key]) {
        null, JsonNull -> emptyList()
        is JsonArray -> {
            if (value.size > max) invalid(field(key), "At most $max items")
            value.mapIndexed { i, item -> (item as? JsonObject)?.let { DetailsReader(it, "${field(key)}[$i]") } ?: invalid(field(key), "Must be a list of objects") }
        }
        else -> invalid(field(key), "Must be a list")
    }

    fun refuse(key: String, message: String): Nothing = invalid(field(key), message)
}
