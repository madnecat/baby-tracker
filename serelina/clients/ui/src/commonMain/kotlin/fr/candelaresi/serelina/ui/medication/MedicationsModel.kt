package fr.candelaresi.serelina.ui.medication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.live.Resource
import fr.candelaresi.serelina.ui.resources.medications
import kotlinx.coroutines.flow.StateFlow

/** Les médicaments d'une personne, tels que le serveur les connaît. */
internal interface MedicationList {
    val list: StateFlow<Resource<List<MedicationResponse>>>
    fun reload()
}

/** La liste des médicaments d'une personne, tenue à jour par le temps réel. */
internal class MedicationsModel(api: SerelinaApi, live: LiveUpdates, key: PersonKey) : ViewModel(), MedicationList {
    // À la première lecture : qui n'ouvre jamais ces feuilles ne la demande pas.
    private val answer by lazy {
        live.resource(viewModelScope, LiveKind.MEDICATION, LiveKind.EVENT, LiveKind.HOUSEHOLD, personId = key.personId) { api.medications(key.householdId, key.personId) }
    }

    override val list: StateFlow<Resource<List<MedicationResponse>>> get() = answer.state

    override fun reload() = answer.reload()

    /** L'état du moment : l'autre parent vient peut-être de donner une dose. Un échec garde l'ancien, et dit pourquoi. */
    suspend fun fresh(): Resource<List<MedicationResponse>> {
        answer.refresh()
        return answer.state.value
    }
}
