package fr.candelaresi.serelina.ui.medication

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved

/** Ajouter un médicament, changer sa fiche, le retirer. Parents seulement. */
internal interface MedicationCardForm : Sending<Unit> {
    /** [medicationId] : `null` pour en ajouter un. */
    fun save(medicationId: String?, card: MedicationRequest)

    fun remove(medicationId: String)
}

internal class MedicationCardModel(
    private val api: SerelinaApi,
    private val key: PersonKey,
    private val medications: MedicationsModel,
    private val onSaved: () -> Unit,
    private val onUnseen: (Panel) -> Unit,
) : FormModel<Unit>(), MedicationCardForm {
    override fun save(medicationId: String?, card: MedicationRequest) = send {
        val result = if (medicationId == null) api.addMedication(key.householdId, key.personId, card) else api.changeMedication(key.householdId, medicationId, card)
        finish(result.problem)
    }

    override fun remove(medicationId: String) = send {
        // Déjà retiré par l'autre parent : c'est ce qu'on voulait.
        finish(api.removeMedication(key.householdId, medicationId).problem.takeUnless { it.refusal == ErrorCode.NOT_FOUND })
    }

    override fun unseen(result: ApiResult<Unit>) {
        notSaved(Panel.Medications(key.personId), result)?.let(onUnseen)
    }

    /** La liste se recharge aussi après un refus : la fiche existe peut-être déjà, ajoutée par l'autre parent. */
    private suspend fun finish(problem: ApiProblem?): ApiResult<Unit> {
        if (problem != ApiProblem.Unreachable) medications.fresh()
        if (problem != null) return ApiResult.Failure(problem)
        onSaved()
        return ApiResult.Success(Unit)
    }
}
