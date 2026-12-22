package fr.candelaresi.serelina.legacy

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.time.Duration
import java.time.Instant

// Le `details` d'une tétée, de la 0.20 (`web/src/lib/breastfeeding.js`, `feedPauses.js`) à la v1.0.

/** L'étiquette gardée quand il y en a plusieurs : la plus parlante d'abord (migration-0.20.md, « Saisies »). */
private val QUALITIES = listOf("hard_latch", "dozed", "searching", "efficient")
private val AFTER_FEED = setOf("satisfied", "still_hungry")
private val SIDES = setOf("left", "right")

private class LegacyPause(val from: Instant, val to: Instant)

/**
 * `side` à gauche ou à droite : tout le temps actif est de ce côté. `both` : la 0.20 ne sait pas combien de chaque
 * côté, la répartition reste vide. Une étiquette ou un « après » inconnu est ignoré, comme dans la 0.20.
 */
internal fun feedDetails(details: LegacyDetails, start: Instant, end: Instant): JsonObject {
    val pauses = pausesOf(details, start, end)
    val side = details.text("side")
    if (side != null && side != "both" && side !in SIDES) reject("details.side : côté inconnu")
    val tags = (details.json["tags"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }
    return buildJsonObject {
        if (side in SIDES) {
            val active = Duration.between(start, end).minus(pauses.fold(Duration.ZERO) { sum, p -> sum + Duration.between(p.from, p.to) })
            val seconds = active.seconds.coerceAtLeast(0)
            put("firstSide", side)
            putJsonObject("sides") {
                put("left", if (side == "left") seconds else 0)
                put("right", if (side == "right") seconds else 0)
            }
        } else {
            details.text("firstSide")?.takeIf { it in SIDES }?.let { put("firstSide", it) }
        }
        if (pauses.isNotEmpty()) {
            put("pauses", buildJsonArray { pauses.forEach { p -> add(buildJsonObject { put("from", p.from.toString()); put("to", p.to.toString()) }) } })
        }
        QUALITIES.firstOrNull { it in tags }?.let { put("quality", it) }
        details.text("afterFeed")?.takeIf { it in AFTER_FEED }?.let { put("afterFeed", it) }
    }
}

/**
 * Les pauses, tenues dans les heures de la tétée. Comme la 0.20 (`pausesOf`) : une pause illisible est ignorée, et
 * une pause restée ouverte dure jusqu'à la fin de la tétée.
 */
private fun pausesOf(details: LegacyDetails, start: Instant, end: Instant): List<LegacyPause> =
    (details.json["pauses"] as? JsonArray).orEmpty().mapNotNull { item ->
        val pause = item as? JsonObject ?: return@mapNotNull null
        val from = pause.instant("from") ?: return@mapNotNull null
        val to = if ((pause["to"] as? JsonPrimitive)?.isString == true) pause.instant("to") ?: return@mapNotNull null else end
        LegacyPause(maxOf(from, start), minOf(to, end)).takeIf { it.to > it.from }
    }.sortedBy { it.from }

private fun JsonObject.instant(key: String): Instant? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.let { runCatching { Instant.parse(it.content) }.getOrNull() }
