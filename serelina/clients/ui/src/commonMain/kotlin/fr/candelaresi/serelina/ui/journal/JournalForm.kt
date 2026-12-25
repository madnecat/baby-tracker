package fr.candelaresi.serelina.ui.journal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import fr.candelaresi.serelina.ui.event.end
import fr.candelaresi.serelina.ui.event.start
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.journal.lane.Slot
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

/** Ce que le Journal change dans une saisie. La réponse : l'identifiant de la saisie. */
internal interface JournalForm : Sending<String> {
    fun change(eventId: String, changes: PatchEventRequest)

    /** [id] : choisi à l'ouverture. La renvoyer après une coupure n'en crée pas une deuxième. */
    fun add(id: String, slot: Slot, details: JsonObject)

    fun remove(eventId: String)

    /** La saisie qu'on vient de corriger : le Journal, où l'on revient, la montre un instant. */
    var justChanged: String?
}

/** [onChanged] : relit le Journal, avant de dire que c'est fait. [onMissed] : un échec, une fois l'écran quitté. */
internal class JournalFormModel(
    private val api: SerelinaApi,
    private val key: PersonKey,
    private val onChanged: suspend () -> Unit,
    private val onMissed: (ApiProblem?) -> Unit,
) : FormModel<String>(), JournalForm {
    override var justChanged by mutableStateOf<String?>(null)

    override fun change(eventId: String, changes: PatchEventRequest) = write { api.patchEvent(key.householdId, eventId, changes).map { it.id } }

    /** Un ajout resté sans réponse : il est peut-être arrivé. */
    private var unanswered: String? = null

    override fun add(id: String, slot: Slot, details: JsonObject) = write {
        // Le type a changé depuis (le serveur ne change pas celui d'une saisie) : l'essai d'avant ne doit pas rester.
        unanswered?.takeIf { it != id }?.let { lost ->
            val removed = api.deleteEvent(key.householdId, lost)
            if (removed.problem != null && removed.problem.refusal != ErrorCode.NOT_FOUND) return@write removed.map { lost }
        }
        val request = PutEventRequest(key.personId, slot.kind.code, "${slot.start}", slot.end?.toString(), details = details)
        val result = api.putEvent(key.householdId, id, request)
        // L'essai d'avant était arrivé, et le créneau a changé depuis : le serveur a rendu l'ancienne saisie.
        val outdated = (result as? ApiResult.Success)?.value?.takeUnless { it.start == slot.start && it.end == slot.end && it.details.filterKeys(SIDES::contains) == details }
        val final = if (outdated == null) result else {
            api.patchEvent(key.householdId, id, PatchEventRequest(request.startedAt, request.endedAt, details = JsonObject(SIDES.filter { it in outdated.details }.associateWith { JsonNull } + details)))
        }
        unanswered = id.takeIf { final.problem == ApiProblem.Unreachable }
        final.map { it.id }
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

/** Ce qu'un ajout dit d'une tétée. */
private val SIDES = setOf("firstSide", "sides")
