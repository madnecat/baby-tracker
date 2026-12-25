package fr.candelaresi.serelina.ui.journal.slot

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.firstSide
import fr.candelaresi.serelina.ui.event.pauseTime
import fr.candelaresi.serelina.ui.event.sidesGiven
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.timeOn
import fr.candelaresi.serelina.ui.journal.lane.Slot
import kotlin.time.Duration
import kotlin.time.Instant
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/**
 * Le temps de chaque côté d'une tétée allongée par [slot] : sans lui, elle garderait son ancienne durée. Ce qu'on ajoute au
 * début va au premier côté, sinon au dernier.
 *
 * `null` : rien à envoyer. Raccourcie, c'est le serveur qui réduit ses côtés ; notée sans répartition, elle n'en a pas.
 */
internal fun EventResponse.sidesAfter(slot: Slot): JsonObject? {
    val end = end ?: return null
    val slotEnd = slot.end ?: return null
    val given = sidesGiven.ifEmpty { return null }
    val added = (slotEnd - slot.start) - (end - start)
    if (added <= Duration.ZERO) return null
    val first = firstSide?.takeIf { it in given } ?: given.first()
    val longer = if (slotEnd == end) first else given.lastOrNull { it != first } ?: first
    return buildJsonObject {
        putJsonObject("sides") { Side.entries.forEach { put(it.code, (timeOn(it, end) + if (it == longer) added else Duration.ZERO).inWholeSeconds) } }
    }
}

/**
 * La saisie telle que le serveur la rendra avec les heures de [slot] : sa durée se lit pendant qu'on tire une poignée. Une
 * tétée raccourcie garde sa répartition, un minuteur compte depuis son nouveau début.
 */
internal fun EventResponse.shownAt(slot: Slot): EventResponse {
    val moved = copy(startedAt = "${slot.start}", endedAt = if (slot.end == null) endedAt else "${slot.end}")
    if (slot.kind != EventKind.Breastfeeding) return moved
    val since = details["sideSince"].takeIf { it != JsonNull }?.jsonPrimitive?.content?.let(Instant::parse)
    val sides = if (slot.end == null) null else sidesAfter(slot) ?: sidesWithin(slot.end - slot.start - moved.pauseTime)
    return moved.copy(
        details = JsonObject(
            details + sides.orEmpty() + if (since != null && (since == start || since < slot.start)) mapOf("sideSince" to JsonPrimitive("${slot.start}")) else emptyMap(),
        ),
    )
}

/** Ses côtés ramenés à [length], comme le fait le serveur. `null` : ils y tiennent déjà. */
private fun EventResponse.sidesWithin(length: Duration): JsonObject? {
    val left = timeOn(Side.Left, start)
    val total = left + timeOn(Side.Right, start)
    if (total <= length) return null
    val kept = (length * (left / total)).inWholeSeconds
    return buildJsonObject {
        putJsonObject("sides") {
            put(Side.Left.code, kept)
            put(Side.Right.code, length.inWholeSeconds - kept)
        }
    }
}
