package fr.candelaresi.serelina.ui.household

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.UpdateChildRequest
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.map
import fr.candelaresi.serelina.ui.api.problem
import fr.candelaresi.serelina.ui.api.refusal
import fr.candelaresi.serelina.ui.flow.FormModel
import fr.candelaresi.serelina.ui.navigation.Panel
import fr.candelaresi.serelina.ui.navigation.notSaved
import fr.candelaresi.serelina.ui.onboarding.CONTRACTIONS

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

/** Supprime le profil d'un enfant. */
internal class ChildRemovalModel(
    private val api: SerelinaApi,
    private val householdId: String,
    private val onSaved: suspend () -> Unit,
    private val onUnseen: (Panel) -> Unit,
) : FormModel<Unit>(), ChildRemoval {
    private var asked: String? = null

    override fun remove(personId: String, hideContractionsOf: List<String>) {
        if (sending) return
        asked = personId
        send {
            val result = api.removeChild(householdId, personId)
            // Un envoi d'avant, resté sans réponse, ou l'autre parent : il n'y est plus, c'est ce qu'on voulait.
            val gone = result is ApiResult.Success || result.problem.refusal == ErrorCode.NOT_FOUND
            if (!gone) return@send result
            // Un échec ici ne se rattrape pas en recommençant, le profil n'est plus là : la fonction se masque aussi dans la fiche du parent.
            hideContractionsOf.forEach { api.setFeature(householdId, it, CONTRACTIONS, enabled = false) }
            onSaved()
            ApiResult.Success(Unit)
        }
    }

    override fun unseen(result: ApiResult<Unit>) {
        asked?.let { notSaved(Panel.RemoveChild(it), result) }?.let(onUnseen)
    }
}
