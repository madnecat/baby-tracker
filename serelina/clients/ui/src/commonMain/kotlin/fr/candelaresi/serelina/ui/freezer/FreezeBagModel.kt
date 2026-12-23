package fr.candelaresi.serelina.ui.freezer

import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.resources.freezer

/** Enregistrer une poche de lait. */
internal interface BagForm : Sending<FreezerBagResponse> {
    fun save(bag: CreateFreezerBagRequest)
}

/** [onSaved] : Aujourd'hui se recharge, avec le numéro de la prochaine poche. */
internal class FreezeBagModel(private val api: SerelinaApi, private val householdId: String, private val onSaved: () -> Unit) :
    FormModel<FreezerBagResponse>(), BagForm {
    /** La poche envoyée sans réponse : elle est peut-être au congélateur. */
    private var unanswered: CreateFreezerBagRequest? = null

    override fun save(bag: CreateFreezerBagRequest) = send {
        val result = api.freezeBag(householdId, bag)
        // Le numéro est toujours envoyé : un renvoi est refusé au lieu de créer une deuxième poche. C'était peut-être la nôtre.
        val ours = if (result.problem.refusal == ErrorCode.FREEZER_REFERENCE_TAKEN && unanswered == bag) sameBag(bag) else null
        val final = if (ours != null) ApiResult.Success(ours) else result
        unanswered = bag.takeIf { final.problem == ApiProblem.Unreachable }
        // Refusée aussi : l'autre parent vient de prendre ce numéro, et Aujourd'hui donne le suivant.
        if (final.problem != ApiProblem.Unreachable) onSaved()
        final
    }

    private suspend fun sameBag(bag: CreateFreezerBagRequest): FreezerBagResponse? =
        (api.freezer(householdId) as? ApiResult.Success)?.value?.bags?.find { it.reference == bag.reference && it.quantityMl == bag.quantityMl && it.frozenOn == bag.frozenOn }
}
