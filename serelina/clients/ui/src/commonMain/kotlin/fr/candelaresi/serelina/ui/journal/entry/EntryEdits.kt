package fr.candelaresi.serelina.ui.journal.entry

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.ui.contraction.Intensity
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.journal.lane.Slot
import fr.candelaresi.serelina.ui.journal.slot.shownAt
import fr.candelaresi.serelina.ui.journal.slot.sidesAfter
import fr.candelaresi.serelina.ui.log.AfterFeed
import fr.candelaresi.serelina.ui.log.BottleContents
import fr.candelaresi.serelina.ui.log.Consistency
import fr.candelaresi.serelina.ui.log.Diaper
import fr.candelaresi.serelina.ui.log.FeedQuality
import fr.candelaresi.serelina.ui.units.Dose
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Les champs touchés. [start], [end] : `null` tant qu'on n'a pas touché à cette heure. */
@Serializable
internal data class EntryChanges(val fields: Map<String, JsonElement> = emptyMap(), val start: Instant? = null, val end: Instant? = null)

/**
 * Ce qu'on a changé dans le détail d'une saisie, tant que ce n'est pas enregistré. [saved] : telle que le serveur la
 * connaît ; elle peut changer pendant ce temps, seuls les champs touchés partent.
 */
internal data class EntryEdits(val saved: EventResponse, private val changes: EntryChanges = EntryChanges()) {
    /** Remettre la valeur d'avant ne compte pas comme un changement. */
    private val pending = changes.fields.filter { (name, value) -> value != (saved.details[name] ?: JsonNull) }

    /** Ses heures enregistrées. `null` : un type que cette version de l'app ne connaît pas. */
    val savedSlot: Slot? = saved.kind?.let { Slot(it, saved.start, saved.end.takeIf { _ -> it.lasts }, running = it.lasts && saved.end == null) }

    /** Ses heures telles qu'on les règle. Celles de l'autre parent l'emportent si les deux ne vont plus ensemble. */
    val slot: Slot? = savedSlot?.let { saved ->
        saved.copy(start = changes.start ?: saved.start, end = saved.end?.let { changes.end ?: it }).takeIf { it.end == null || it.end > it.start } ?: saved
    }

    val hoursChanged get() = slot != savedSlot

    /** Telle qu'on la voit : avec ce qui est changé. */
    val shown: EventResponse = saved.copy(details = JsonObject((saved.details + changes.fields).filterValues { it != JsonNull })).let { event ->
        if (slot == null || !hoursChanged) event else event.shownAt(slot)
    }

    val any get() = pending.isNotEmpty() || hoursChanged

    /** Seulement ce qui est touché : une heure laissée garde ses secondes, et ce que l'autre parent en a fait. */
    fun toRequest() = PatchEventRequest(
        slot?.start?.takeIf { it != savedSlot?.start }?.toString(),
        slot?.end?.takeIf { it != savedSlot?.end }?.toString(),
        JsonObject(pending + slot?.let(saved::sidesAfter).orEmpty()),
    )

    fun withHours(slot: Slot) = copy(changes = changes.copy(start = slot.start.takeIf { it != savedSlot?.start }, end = slot.end.takeIf { it != savedSlot?.end }))

    /** Un `null` retire le champ. */
    private fun with(vararg fields: Pair<String, JsonElement?>) = copy(changes = changes.copy(fields = changes.fields + fields.map { (name, value) -> name to (value ?: JsonNull) }))

    private fun withChoice(name: String, code: String?) = with(name to code?.let(::JsonPrimitive))

    fun withQuality(quality: FeedQuality?) = withChoice("quality", quality?.code)

    fun withAfterFeed(after: AfterFeed?) = withChoice("afterFeed", after?.code)

    fun withIntensity(intensity: Intensity?) = withChoice("intensity", intensity?.code)

    fun withVolume(ml: Int) = with("volumeMl" to JsonPrimitive(ml))

    fun withContents(contents: BottleContents?) = withChoice("contents", contents?.code)

    fun withDiaper(diaper: Diaper): EntryEdits {
        val edits = with("wet" to JsonPrimitive(diaper.wet), "dirty" to JsonPrimitive(diaper.dirty))
        // Sans selles, une consistance ne veut plus rien dire.
        return if (diaper.dirty) edits else edits.withConsistency(null)
    }

    fun withConsistency(consistency: Consistency?) = withChoice("consistency", consistency?.code)

    fun withTemperature(tenthsC: Int) = with("tenthsC" to JsonPrimitive(tenthsC))

    fun withDose(dose: Dose?) = with("doseAmount" to dose?.toJson())

    /** Enregistré : ce que [request] portait n'est plus à envoyer. Ce qui a changé depuis le reste. */
    fun without(request: PatchEventRequest) = copy(
        changes = EntryChanges(
            changes.fields.filterNot { (name, value) -> request.details?.get(name) == value },
            changes.start?.takeIf { "$it" != request.startedAt },
            changes.end?.takeIf { "$it" != request.endedAt },
        ),
    )

    /** De quoi les retrouver après une rotation. */
    fun toText(): String = Json.encodeToString(changes)

    companion object {
        fun of(saved: EventResponse, text: String) = EntryEdits(saved, Json.decodeFromString<EntryChanges>(text))
    }
}

/** Les changements en cours de [event], gardés quand on tourne le téléphone. */
@Stable
internal class EntryEditing(event: EventResponse, text: String, private val onText: (String) -> Unit) {
    var edits by mutableStateOf(EntryEdits.of(event, text))
        private set

    fun change(edits: EntryEdits) {
        this.edits = edits
        onText(edits.toText())
    }

    private var sent: PatchEventRequest? = null

    fun reread(event: EventResponse) {
        edits = edits.copy(saved = event)
    }

    /** Ce que part enregistrer l'appui. */
    fun send(): PatchEventRequest = edits.toRequest().also { sent = it }

    /** Enregistré. Un champ touché pendant l'envoi reste à enregistrer. */
    fun saved() = sent?.let { change(edits.without(it)) }
}

@Composable
internal fun rememberEntryEditing(event: EventResponse): EntryEditing {
    var text by rememberSaveable(event.id) { mutableStateOf(Json.encodeToString(EntryChanges())) }
    val editing = remember(event.id) { EntryEditing(event, text) { text = it } }
    // Relue après une écriture, d'ici ou de l'autre parent : ce qui est changé ici et pas encore envoyé reste.
    if (editing.edits.saved != event) editing.reread(event)
    return editing
}
