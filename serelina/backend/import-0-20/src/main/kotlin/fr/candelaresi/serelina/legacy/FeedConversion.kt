package fr.candelaresi.serelina.legacy

import fr.candelaresi.serelina.domain.event.AfterFeed
import fr.candelaresi.serelina.domain.event.BreastfeedingDetails
import fr.candelaresi.serelina.domain.event.FeedQuality
import fr.candelaresi.serelina.domain.event.Pause
import fr.candelaresi.serelina.domain.event.Side
import fr.candelaresi.serelina.domain.event.SideTimes
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Duration
import java.time.Instant

// Le `details` d'une tétée, de la 0.20 (`web/src/lib/breastfeeding.js`, `feedPauses.js`) à la v1.0.

/** L'étiquette gardée quand il y en a plusieurs : la plus parlante d'abord (migration-0.20.md, « Saisies »). */
private val QUALITIES = listOf(FeedQuality.HARD_LATCH, FeedQuality.DOZED, FeedQuality.SEARCHING, FeedQuality.EFFICIENT)

/** Une pause terminée, dans les heures de la tétée. */
private class ClosedPause(val from: Instant, val to: Instant)

/**
 * `side` à gauche ou à droite : tout le temps actif est de ce côté. `both` : la 0.20 ne sait pas combien de chaque
 * côté, la répartition reste vide. Une étiquette ou un « après » inconnu est ignoré, comme dans la 0.20.
 */
internal fun feedDetails(details: LegacyDetails, start: Instant, end: Instant, tolerances: Tolerances): JsonObject {
    val pauses = pausesOf(details, start, end, tolerances)
    val sideCode = details.text("side")
    val onlySide = Side.entries.firstOrNull { it.code == sideCode }
    if (onlySide == null && sideCode != null && sideCode != "both") reject("details.side : côté inconnu")

    val tags = (details.json["tags"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }
    val qualities = QUALITIES.filter { it.code in tags }
    if (qualities.size > 1) tolerances.count(Tolerance.TAGS_REDUCED)

    val active = pauses.fold(Duration.between(start, end)) { left, pause -> left - Duration.between(pause.from, pause.to) }.seconds.toInt()
    return BreastfeedingDetails(
        firstSide = onlySide ?: Side.entries.firstOrNull { it.code == details.text("firstSide") },
        sides = when (onlySide) {
            Side.LEFT -> SideTimes(leftSeconds = active, rightSeconds = 0)
            Side.RIGHT -> SideTimes(leftSeconds = 0, rightSeconds = active)
            null -> null
        },
        pauses = pauses.map { Pause(it.from, it.to) },
        quality = qualities.firstOrNull(),
        afterFeed = AfterFeed.entries.firstOrNull { it.code == details.text("afterFeed") },
        currentSide = null,
        sideSince = null,
    ).toJson()
}

/**
 * Les pauses, tenues dans les heures de la tétée. Comme la 0.20 (`pausesOf`) : une pause illisible est ignorée, et
 * une pause restée ouverte dure jusqu'à la fin de la tétée. Deux pauses qui se chevauchent n'en font qu'une.
 */
private fun pausesOf(details: LegacyDetails, start: Instant, end: Instant, tolerances: Tolerances): List<ClosedPause> {
    val items = (details.json["pauses"] as? JsonArray).orEmpty()
    val read = items.mapNotNull { (it as? JsonObject)?.closedPause(start, end) }.sortedBy { it.from }
    val merged = mutableListOf<ClosedPause>()
    for (pause in read) {
        val last = merged.lastOrNull()
        if (last != null && pause.from <= last.to) merged[merged.lastIndex] = ClosedPause(last.from, maxOf(last.to, pause.to)) else merged += pause
    }
    if (merged.size != items.size) tolerances.count(Tolerance.PAUSES_CHANGED)
    return merged
}

private fun JsonObject.closedPause(start: Instant, end: Instant): ClosedPause? {
    val from = instant("from") ?: return null
    val isOpen = (this["to"] as? JsonPrimitive)?.isString != true
    val to = if (isOpen) end else instant("to") ?: return null
    return ClosedPause(maxOf(from, start), minOf(to, end)).takeIf { it.to > it.from }
}

private fun JsonObject.instant(key: String): Instant? =
    (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.let { runCatching { Instant.parse(it.content) }.getOrNull() }
