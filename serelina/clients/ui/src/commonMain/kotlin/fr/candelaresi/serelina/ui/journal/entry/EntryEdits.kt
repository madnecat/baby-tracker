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
import fr.candelaresi.serelina.ui.log.BottleContents
import fr.candelaresi.serelina.ui.log.Consistency
import fr.candelaresi.serelina.ui.log.Diaper
import fr.candelaresi.serelina.ui.units.Dose
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Ce qu'on a changé dans le détail d'une saisie, tant que ce n'est pas enregistré. [saved] : telle que le serveur la
 * connaît ; elle peut changer pendant ce temps, seuls les champs touchés partent.
 */
internal data class EntryEdits(val saved: EventResponse, private val changed: Map<String, JsonElement> = emptyMap()) {
    /** Telle qu'on la voit : avec ce qui est changé. */
    val shown: EventResponse = saved.copy(details = JsonObject((saved.details + changed).filterValues { it != JsonNull }))

    /** Remettre la valeur d'avant ne compte pas comme un changement. */
    private val pending = changed.filter { (name, value) -> value != (saved.details[name] ?: JsonNull) }

    val any get() = pending.isNotEmpty()

    fun toRequest() = PatchEventRequest(details = JsonObject(pending))

    /** Un `null` retire le champ. */
    private fun with(vararg fields: Pair<String, JsonElement?>) = copy(changed = changed + fields.map { (name, value) -> name to (value ?: JsonNull) })

    fun withChoice(name: String, code: String?) = with(name to code?.let(::JsonPrimitive))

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

    /** De quoi les retrouver après une rotation. */
    fun toText(): String = JsonObject(changed).toString()

    companion object {
        fun of(saved: EventResponse, text: String) = EntryEdits(saved, Json.parseToJsonElement(text) as JsonObject)
    }
}

/** Les changements en cours de [event], gardés quand on tourne le téléphone. */
@Stable
internal class EntryEditing(private val event: EventResponse, text: String, private val onText: (String) -> Unit) {
    var edits by mutableStateOf(EntryEdits.of(event, text))
        private set

    fun change(edits: EntryEdits) {
        this.edits = edits
        onText(edits.toText())
    }

    fun clear() = change(EntryEdits(event))
}

@Composable
internal fun rememberEntryEditing(event: EventResponse): EntryEditing {
    var text by rememberSaveable(event.id) { mutableStateOf("{}") }
    return remember(event) { EntryEditing(event, text) { text = it } }
}
