package fr.candelaresi.serelina.ui.freezer.stock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved

/**
 * Un changement du congélateur. Aucun ne se répète sans risque : le serveur refuse le second (`409`), même quand le
 * premier était bien arrivé et que seule sa réponse s'est perdue. [onChanged] : relit le stock, et la carte d'Aujourd'hui.
 */
internal abstract class BagModel<T>(protected val api: SerelinaApi, protected val householdId: String, private val onChanged: suspend () -> Unit) : FormModel<T>() {
    /** Ce qui est parti sans réponse. */
    private var lost: Any? = null

    /** [what] : ce qu'on demande, pour reconnaître un second essai. [alreadyDone] : cet essai, refusé, avait en fait réussi. */
    protected fun change(what: Any, alreadyDone: (FreezerResponse) -> T?, call: suspend () -> ApiResult<T>) = send {
        val result = call()
        val refused = result.problem is ApiProblem.Refused
        val arrived = if (refused && lost == what) (api.freezer(householdId) as? ApiResult.Success)?.value?.let(alreadyDone) else null
        val final = if (arrived == null) result else ApiResult.Success(arrived)
        if (final.problem == ApiProblem.Unreachable) lost = what else {
            lost = null
            // Refusé aussi : le stock a changé ailleurs, et l'écran doit le montrer.
            onChanged()
        }
        final
    }
}

/** Corrige une poche. Envoyer les mêmes valeurs ne change rien : un second essai est sans risque. */
internal class BagChangesModel(api: SerelinaApi, householdId: String, onChanged: suspend () -> Unit, private val onUnseen: (Panel) -> Unit) :
    BagModel<Unit>(api, householdId, onChanged), BagChanges {
    private var bagId: String? = null
    override var reference by mutableStateOf<Int?>(null)
        private set

    override fun save(bagId: String, bag: UpdateFreezerBagRequest) {
        if (sending) return
        this.bagId = bagId
        reference = bag.reference
        change(bag, alreadyDone = { null }) { api.changeBag(householdId, bagId, bag).map { } }
    }

    override fun unseen(result: ApiResult<Unit>) {
        bagId?.let { notSaved(Panel.Bag(it), result) }?.let(onUnseen)
    }
}

internal class BagDiscardModel(api: SerelinaApi, householdId: String, onChanged: suspend () -> Unit, private val onUnseen: (Panel) -> Unit) :
    BagModel<Unit>(api, householdId, onChanged), BagDiscard {
    private var bagId: String? = null

    override fun discard(bagId: String) {
        if (sending) return
        this.bagId = bagId
        change(bagId, alreadyDone = { freezer -> Unit.takeIf { freezer.history.any { it.id == bagId && it.status == DISCARDED } } }) {
            api.discardBag(householdId, bagId).map { }
        }
    }

    override fun unseen(result: ApiResult<Unit>) {
        bagId?.let { notSaved(Panel.DiscardBag(it), result) }?.let(onUnseen)
    }
}

internal class ThawingModel(api: SerelinaApi, householdId: String, onChanged: suspend () -> Unit, private val onUnseen: (Panel) -> Unit) :
    BagModel<List<FreezerBagResponse>>(api, householdId, onChanged), Thawing {
    private var form: Panel = Panel.Thaw

    /** Demandées par cette feuille, sans réponse : elles sont peut-être déjà sorties. */
    private var unanswered: List<String>? = null

    override fun thaw(bagIds: List<String>, form: Panel) {
        if (sending) return
        this.form = form
        change(bagIds.toSet(), alreadyDone = { it.thawed(bagIds) }) {
            // Le stock relu, les options ne sont plus les mêmes : ne pas en sortir d'autres en plus.
            val before = unanswered?.takeIf { it.toSet() != bagIds.toSet() }
            if (before != null) when (val stock = api.freezer(householdId)) {
                is ApiResult.Failure -> return@change stock
                is ApiResult.Success -> stock.value.thawed(before)?.let {
                    unanswered = null
                    return@change ApiResult.Success(it)
                }
            }
            val result = api.thawBags(householdId, bagIds).map { it.bags }
            unanswered = bagIds.takeIf { result.problem == ApiProblem.Unreachable }
            result
        }
    }

    /** [bagIds], si elles sont toutes sorties. */
    private fun FreezerResponse.thawed(bagIds: List<String>) = history.filter { it.id in bagIds && it.status == USED }.takeIf { it.size == bagIds.size }

    override fun forget() {
        super.forget()
        unanswered = null
    }

    override fun unseen(result: ApiResult<List<FreezerBagResponse>>) {
        notSaved(form, result)?.let(onUnseen)
    }
}

/** Un échec sans sa feuille ne se dit pas : l'historique montre que la poche est toujours sortie, avec « Annuler ». */
internal class ThawUndoModel(api: SerelinaApi, householdId: String, onChanged: suspend () -> Unit) :
    BagModel<Unit>(api, householdId, onChanged), ThawUndo {
    override fun undo(bagIds: List<String>) = change(bagIds.toSet(), alreadyDone = { freezer ->
        Unit.takeIf { freezer.bags.map { it.id }.containsAll(bagIds) }
    }) { api.unthawBags(householdId, bagIds).map { } }
}

/** Les états d'une poche, dans l'API. */
internal const val USED = "used"
internal const val DISCARDED = "discarded"
