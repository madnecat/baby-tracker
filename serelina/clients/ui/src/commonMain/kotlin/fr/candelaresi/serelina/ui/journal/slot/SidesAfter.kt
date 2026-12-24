package fr.candelaresi.serelina.ui.journal.slot

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.firstSide
import fr.candelaresi.serelina.ui.event.sidesGiven
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.event.timeOn
import fr.candelaresi.serelina.ui.journal.lane.Slot
import kotlin.time.Duration
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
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
