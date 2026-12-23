package fr.candelaresi.serelina.ui.log

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.rememberSaveable
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.ui.event.EventKind
import fr.candelaresi.serelina.ui.event.Side
import fr.candelaresi.serelina.ui.event.dirty
import fr.candelaresi.serelina.ui.event.doseUnit
import fr.candelaresi.serelina.ui.event.kind
import fr.candelaresi.serelina.ui.event.wet
import fr.candelaresi.serelina.ui.medication.Dose
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Une saisie remplie, prête à partir. Un type qui dure (sommeil, sortie…) démarre un minuteur.
 *
 * [id] : choisi à l'ouverture de la feuille ([rememberEntryId]). La renvoyer après une coupure n'en crée pas une deuxième.
 */
@Immutable
internal data class EntryDraft(val id: String, val kind: EventKind, val moment: Moment, val details: JsonObject = JsonObject(emptyMap()), val medicationId: String? = null) {
    fun toRequest(personId: String, now: Instant) = PutEventRequest(
        personId,
        kind.code,
        // À la milliseconde : le serveur rend la même heure que celle envoyée.
        Instant.fromEpochMilliseconds(moment.at(now).toEpochMilliseconds()).toString(),
        medicationId = medicationId,
        details = details,
    )

    companion object {
        fun feed(id: String, side: Side) = EntryDraft(id, EventKind.Breastfeeding, Moment.Now, buildJsonObject { put("firstSide", side.code) })

        fun bottle(id: String, moment: Moment, volumeMl: Int, contents: BottleContents?) = of(id, EventKind.Bottle, moment) {
            put("volumeMl", volumeMl)
            if (contents != null) put("contents", contents.code)
        }

        fun diaper(id: String, moment: Moment, diaper: Diaper, consistency: Consistency?) = of(id, EventKind.Diaper, moment) {
            put("wet", diaper.wet)
            put("dirty", diaper.dirty)
            if (consistency != null && diaper.dirty) put("consistency", consistency.code)
        }

        fun temperature(id: String, moment: Moment, tenthsC: Int) = of(id, EventKind.Temperature, moment) { put("tenthsC", tenthsC) }

        /** Sans [dose], le serveur note celle de la fiche s'il y en a une. */
        fun dose(id: String, moment: Moment, medication: MedicationResponse, dose: Dose?) = of(id, EventKind.Medication, moment) {
            if (dose != null) put("doseAmount", dose.toJson())
            medication.doseUnit?.let { put("doseUnit", it) }
        }.copy(medicationId = medication.id)

        private fun of(id: String, kind: EventKind, moment: Moment, details: JsonObjectBuilder.() -> Unit) = EntryDraft(id, kind, moment, buildJsonObject(details))
    }
}

/** L'identifiant de la saisie de cette feuille : le même jusqu'à ce qu'elle se ferme. */
@Composable
internal fun rememberEntryId(): String = rememberSaveable { Uuid.random().toString() }
