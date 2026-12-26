package fr.candelaresi.serelina.ui.household

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved

/**
 * Change le profil d'un enfant. [onSaved] : relit le compte, où les en-têtes et les menus prennent les prénoms et les âges.
 * [formOf] : la feuille à rouvrir si l'envoi échoue une fois refermée ; `null`, quand le changement se fait sur place.
 */
internal class ProfileModel(
    private val api: SerelinaApi,
    private val householdId: String,
    private val onSaved: suspend () -> Unit,
    private val formOf: (String, UpdateChildRequest) -> Panel? = { _, _ -> null },
    private val onUnseen: (Panel) -> Unit = {},
) : FormModel<Unit>(), ProfileForm {
    override var sentFor by mutableStateOf<String?>(null)
        private set
    override var sent by mutableStateOf<UpdateChildRequest?>(null)
        private set

    override fun change(personId: String, changes: UpdateChildRequest) {
        if (sending) return
        sentFor = personId
        sent = changes
        send {
            val result = api.changeChild(householdId, personId, changes)
            if (result is ApiResult.Success) onSaved()
            result.map { }
        }
    }

    override fun unseen(result: ApiResult<Unit>) {
        val form = sentFor?.let { id -> sent?.let { formOf(id, it) } } ?: return
        notSaved(form, result)?.let(onUnseen)
    }
}
