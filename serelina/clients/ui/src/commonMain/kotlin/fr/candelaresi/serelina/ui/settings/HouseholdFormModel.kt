package fr.candelaresi.serelina.ui.settings

import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.flow.FormModel

/**
 * La plage de nuit, ou le fuseau. [onSaved] : tout ce qui en dépend se relit avant que l'écran ne se ferme.
 * [onUnseen] : refusé, une fois l'écran quitté.
 */
internal class HouseholdFormModel(
    private val api: SerelinaApi,
    private val householdId: String,
    private val onSaved: suspend (HouseholdResponse) -> Unit,
    private val onUnseen: () -> Unit,
) : FormModel<Unit>(), HouseholdForm {
    override fun change(changes: UpdateHouseholdRequest) = send {
        val result = api.changeHousehold(householdId, changes)
        if (result is ApiResult.Success) onSaved(result.value)
        result.map { }
    }

    override fun unseen(result: ApiResult<Unit>) {
        if (result.problem != null) onUnseen()
    }
}
