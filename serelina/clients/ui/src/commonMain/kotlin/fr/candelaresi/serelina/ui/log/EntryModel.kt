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
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved
import kotlin.time.Instant
import kotlinx.serialization.json.JsonObject

/** Ce que les feuilles de saisie envoient. */
internal interface EntryForm : Sending<EventResponse> {
    /** Note une saisie, ou démarre un minuteur. */
    fun save(draft: EntryDraft)

    /** Complète une tétée finie : comment elle s'est passée (H2.6). */
    fun describe(eventId: String, details: JsonObject)
}

/** [onSaved] : Aujourd'hui se recharge, même si le temps réel est coupé. [onUnseen] : une saisie perdue, feuille déjà fermée. */
internal class EntryModel(private val api: SerelinaApi, private val key: PersonKey, now: () -> Instant, private val onSaved: () -> Unit, private val onUnseen: (Panel) -> Unit) :
    FormModel<EventResponse>(), EntryForm {
    private val sender = EntrySender(api, key, now)

    /** La feuille à rouvrir si l'envoi échoue. Rien pour la fin d'une tétée, déjà enregistrée. */
    private var form: Panel? = null

    override fun save(draft: EntryDraft) {
        if (sending) return
        form = Panel.Entry(draft.kind, key.personId)
        send { put(draft) }
    }

    private suspend fun put(draft: EntryDraft): ApiResult<EventResponse> {
        // Même refusée : un minuteur démarré ailleurs, une fonction éteinte… Aujourd'hui était en retard.
        return sender.send(draft).also { if (it.problem != ApiProblem.Unreachable) onSaved() }
    }

    override fun describe(eventId: String, details: JsonObject) {
        if (sending) return
        form = null
        send { api.patchEvent(key.householdId, eventId, PatchEventRequest(details = details)).also { if (it is ApiResult.Success) onSaved() } }
    }

    override fun unseen(result: ApiResult<EventResponse>) {
        notSaved(form ?: return, result)?.let(onUnseen)
    }
}
