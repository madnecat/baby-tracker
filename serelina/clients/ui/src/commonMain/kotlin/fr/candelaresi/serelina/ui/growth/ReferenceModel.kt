package fr.candelaresi.serelina.ui.growth

import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.child.ChildSex
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved

/**
 * Enregistre les courbes choisies dans le profil de l'enfant. [onSaved] : relit la croissance, avec ses courbes.
 * [onUnseen] : un échec, feuille déjà fermée.
 */
internal class ReferenceModel(
    private val api: SerelinaApi,
    private val key: PersonKey,
    private val onSaved: suspend () -> Unit,
    private val onUnseen: (Panel) -> Unit,
) : FormModel<ChildSex>(), ReferenceForm {
    override fun choose(reference: ChildSex) = send {
        val result = api.changeChild(key.householdId, key.personId, UpdateChildRequest(growthReference = reference.code))
        if (result is ApiResult.Success) onSaved()
        result.map { reference }
    }

    override fun unseen(result: ApiResult<ChildSex>) {
        notSaved(Panel.GrowthReference(key.personId), result)?.let(onUnseen)
    }
}
