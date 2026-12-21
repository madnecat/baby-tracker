package fr.candelaresi.serelina.app.export

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.HouseholdExport
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonObject
import java.io.OutputStream

/**
 * Le JSON de l'export (B-113) : un [HouseholdExport], dont le champ `events` est écrit saisie par saisie. Des
 * années de saisies ne tiennent donc jamais ensemble en mémoire.
 */
internal fun writeJson(data: HouseholdExport, events: Sequence<EventResponse>, out: OutputStream) {
    val writer = out.bufferedWriter()
    ApiJson.encodeToJsonElement(HouseholdExport.serializer(), data).jsonObject.entries.forEachIndexed { index, (name, value) ->
        writer.append(if (index == 0) '{' else ',').append('"').append(name).append("\":")
        if (name == "events") {
            writer.append('[')
            events.forEachIndexed { i, event ->
                if (i > 0) writer.append(',')
                writer.append(ApiJson.encodeToString(EventResponse.serializer(), event))
            }
            writer.append(']')
        } else {
            writer.append(ApiJson.encodeToString(JsonElement.serializer(), value))
        }
    }
    writer.append('}').flush()
}
