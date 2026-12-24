package fr.candelaresi.serelina.ui.journal

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.contract.PutEventRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.journal.slot.Slot
import kotlinx.serialization.json.JsonObject

/** Ce que le Journal change dans une saisie. La réponse : l'identifiant de la saisie. */
internal interface JournalForm : Sending<String> {
    fun change(eventId: String, changes: PatchEventRequest)

    /** [id] : choisi à l'ouverture. La renvoyer après une coupure n'en crée pas une deuxième. */
    fun add(id: String, slot: Slot, details: JsonObject)

    fun remove(eventId: String)
}

/** [onChanged] : relit le Journal, avant de dire que c'est fait. [onMissed] : un échec, une fois l'écran quitté. */
internal class JournalFormModel(
    private val api: SerelinaApi,
    private val key: PersonKey,
    private val onChanged: suspend () -> Unit,
    private val onMissed: (ApiProblem?) -> Unit,
) : FormModel<String>(), JournalForm {
    override fun change(eventId: String, changes: PatchEventRequest) = write { api.patchEvent(key.householdId, eventId, changes).map { it.id } }

    override fun add(id: String, slot: Slot, details: JsonObject) = write {
        api.putEvent(key.householdId, id, PutEventRequest(key.personId, slot.kind.code, "${slot.start}", slot.end?.toString(), details = details)).map { it.id }
    }

    override fun remove(eventId: String) = write {
        val result = api.deleteEvent(key.householdId, eventId)
        // Déjà effacée, par l'autre parent ou par un essai resté sans réponse : c'est ce qu'on voulait.
        if (result.problem.refusal == ErrorCode.NOT_FOUND) ApiResult.Success(eventId) else result.map { eventId }
    }

    private fun write(call: suspend () -> ApiResult<String>) = send {
        // Même refusée : la saisie a changé entre-temps, l'écran était en retard.
        call().also { if (it.problem != ApiProblem.Unreachable) onChanged() }
    }

    override fun unseen(result: ApiResult<String>) = onMissed(result.problem)
}
