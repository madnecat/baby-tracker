package fr.candelaresi.serelina.ui.household

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.live.LiveAnswers
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.StateFlow

/** Les membres et les invitations du foyer, tenus à jour par le temps réel tant qu'un écran les montre. */
internal class HouseholdModel(private val api: SerelinaApi, live: LiveUpdates, private val householdId: String) : ViewModel(), HouseholdReader {
    private val answers = LiveAnswers(viewModelScope, live, LiveKind.HOUSEHOLD)

    override val household: StateFlow<Resource<HouseholdResponse>> = answers.answer(Unit) { api.household(householdId) }

    override fun retry() = answers.reload()

    /** Après un changement : attend la nouvelle liste. */
    suspend fun refresh() {
        answers.refresh()
    }
}
