package fr.candelaresi.serelina.ui.growth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.live.LiveAnswers
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.StateFlow

/** Les mesures et les courbes d'un enfant, tenues à jour par le temps réel tant qu'un écran les montre. */
internal class GrowthModel(private val api: SerelinaApi, live: LiveUpdates, private val key: PersonKey) : ViewModel(), GrowthReader {
    // Le foyer aussi : le sexe et la naissance de l'enfant changent les courbes.
    private val answers = LiveAnswers(viewModelScope, live, LiveKind.GROWTH, LiveKind.HOUSEHOLD, personId = key.personId)

    override val growth: StateFlow<Resource<GrowthResponse>> = answers.answer(Unit) { api.growth(key.householdId, key.personId) }

    override fun retry() = answers.reload()

    /** Après un changement : attend les nouvelles courbes. */
    suspend fun refresh() {
        answers.refresh()
    }
}
