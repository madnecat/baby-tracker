package fr.candelaresi.serelina.ui.log

import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.flow.Sending
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject

/** Ce que les feuilles de saisie envoient. */
internal interface EntryForm : Sending<EventResponse> {
    /** Note une saisie, ou démarre un minuteur. */
    fun save(draft: EntryDraft)

    /** Complète une tétée finie : comment elle s'est passée (H2.6). */
    fun describe(eventId: String, details: JsonObject)
}

/** [onSaved] : Aujourd'hui se recharge, même si le temps réel est coupé. */
internal class EntryModel(private val api: SerelinaApi, private val key: PersonKey, now: () -> Instant, private val onSaved: () -> Unit) :
    FormModel<EventResponse>(), EntryForm {
    private val sender = EntrySender(api, key, now)

    override fun save(draft: EntryDraft) = send {
        // Même refusée : un minuteur démarré ailleurs, une fonction éteinte… Aujourd'hui était en retard.
        sender.send(draft).also { if (it.problem != ApiProblem.Unreachable) onSaved() }
    }

    override fun describe(eventId: String, details: JsonObject) = send {
        api.patchEvent(key.householdId, eventId, PatchEventRequest(details = details)).also { if (it is ApiResult.Success) onSaved() }
    }
}
