package fr.candelaresi.serelina.ui.growth

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved

/** Supprime une mesure. [onChanged], [onUnseen] : voir [MeasureFormModel]. */
internal class MeasureRemovalModel(
    private val api: SerelinaApi,
    private val key: PersonKey,
    private val onChanged: suspend () -> Unit,
    private val onUnseen: (Panel) -> Unit,
) : FormModel<String>(), MeasureRemoval {
    private var asked: Panel? = null

    override fun remove(id: String) {
        if (sending) return
        asked = Panel.RemoveMeasure(key.personId, id)
        send {
            val result = api.removeMeasurement(key.householdId, key.personId, id)
            if (result.problem != ApiProblem.Unreachable) onChanged()
            // Déjà supprimée, par l'autre parent ou par un essai resté sans réponse : c'est ce qu'on voulait.
            if (result.problem.refusal == ErrorCode.NOT_FOUND) ApiResult.Success(id) else result.map { id }
        }
    }

    override fun unseen(result: ApiResult<String>) {
        asked?.let { notSaved(it, result) }?.let(onUnseen)
    }
}
