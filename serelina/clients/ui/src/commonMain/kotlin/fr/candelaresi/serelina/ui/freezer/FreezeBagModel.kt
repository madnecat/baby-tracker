package fr.candelaresi.serelina.ui.freezer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.flow.Sending
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved
import fr.candelaresi.serelina.ui.resources.freezer

/** Enregistrer une poche de lait. */
internal interface BagForm : Sending<FreezerBagResponse> {
    /**
     * Le numéro d'une poche envoyée sans réponse, à garder pour réessayer : elle est peut-être déjà au congélateur, et le
     * numéro suivant en créerait une deuxième. `null` : prendre le suivant.
     */
    val pendingReference: Int?

    fun save(bag: CreateFreezerBagRequest)
}

/** [onSaved] : Aujourd'hui se recharge, avec le numéro de la prochaine poche. [onUnseen] : une poche perdue, feuille déjà fermée. */
internal class FreezeBagModel(
    private val api: SerelinaApi,
    private val householdId: String,
    private val onSaved: () -> Unit,
    private val onUnseen: (Panel) -> Unit,
) : FormModel<FreezerBagResponse>(), BagForm {
    private var unanswered by mutableStateOf<CreateFreezerBagRequest?>(null)

    override val pendingReference get() = unanswered?.reference

    override fun save(bag: CreateFreezerBagRequest) = send {
        val before = unanswered
        val final = before?.let { arrived(it, bag) } ?: api.freezeBag(householdId, bag)
        // Une première poche sans réponse le reste : c'est elle qu'il faudra chercher.
        unanswered = (before ?: bag).takeIf { final.problem == ApiProblem.Unreachable }
        // Refusée aussi : l'autre parent vient de prendre ce numéro, et Aujourd'hui donne le suivant.
        if (final.problem != ApiProblem.Unreachable) onSaved()
        final
    }

    /** L'essai d'avant est-il arrivé sans qu'on le sache ? La poche existe alors : la corriger si [bag] a changé. `null` : non. */
    private suspend fun arrived(before: CreateFreezerBagRequest, bag: CreateFreezerBagRequest): ApiResult<FreezerBagResponse>? {
        val bags = when (val freezer = api.freezer(householdId)) {
            is ApiResult.Success -> freezer.value.bags
            is ApiResult.Failure -> return freezer
        }
        val ours = bags.find { it.reference == before.reference && it.quantityMl == before.quantityMl && it.frozenOn == before.frozenOn } ?: return null
        if (bag == before) return ApiResult.Success(ours)
        return api.changeBag(householdId, ours.id, UpdateFreezerBagRequest(bag.quantityMl, bag.frozenOn, bag.expiresOn, bag.reference, bag.notes.orEmpty()))
    }

    override fun forget() {
        super.forget()
        unanswered = null
    }

    override fun unseen(result: ApiResult<FreezerBagResponse>) {
        notSaved(Panel.FreezeBag, result)?.let(onUnseen)
    }
}
