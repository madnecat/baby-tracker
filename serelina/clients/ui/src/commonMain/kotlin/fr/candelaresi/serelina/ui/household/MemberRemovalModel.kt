package fr.candelaresi.serelina.ui.household

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved

/**
 * Retire un membre, ou quitte le foyer. [onQuit] : c'est voulu, Aujourd'hui ne doit pas dire que l'accès a pris fin ; le
 * compte se relit, il a un autre foyer. La liste de l'ancien, elle, ne répond plus. [onSaved] : relit la liste et le compte.
 */
internal class MemberRemovalModel(
    private val api: SerelinaApi,
    private val householdId: String,
    private val myAccountId: String,
    private val onQuit: suspend () -> Unit,
    private val onSaved: suspend () -> Unit,
    private val onUnseen: (Panel) -> Unit,
) : FormModel<Unit>(), MemberRemoval {
    private var asked: String? = null

    override fun remove(accountId: String) {
        if (sending) return
        asked = accountId
        send {
            val result = api.removeMember(householdId, accountId)
            val gone = result is ApiResult.Success || result.problem.refusal == ErrorCode.NOT_FOUND
            if (gone && accountId == myAccountId) {
                onQuit()
                return@send ApiResult.Success(Unit)
            }
            // Dernier parent : l'autre vient de partir, et la liste relue le montre (planche H5.15).
            if (gone || result.problem.refusal == ErrorCode.LAST_PARENT) onSaved()
            if (gone) ApiResult.Success(Unit) else result
        }
    }

    override fun unseen(result: ApiResult<Unit>) {
        asked?.let { notSaved(Panel.RemoveMember(it), result) }?.let(onUnseen)
    }
}
