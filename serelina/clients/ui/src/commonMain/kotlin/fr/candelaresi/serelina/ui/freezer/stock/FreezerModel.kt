package fr.candelaresi.serelina.ui.freezer.stock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.ThawPlanResponse
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.live.LiveAnswers
import fr.candelaresi.serelina.ui.live.LiveUpdates
import fr.candelaresi.serelina.ui.live.Resource
import kotlinx.coroutines.flow.StateFlow

/** Le congélateur et ses suggestions, tenus à jour par le temps réel tant qu'un écran les montre. */
internal class FreezerModel(private val api: SerelinaApi, live: LiveUpdates, private val householdId: String) : ViewModel(), FreezerReader {
    private val answers = LiveAnswers(viewModelScope, live, LiveKind.FREEZER)

    override val freezer: StateFlow<Resource<FreezerResponse>> = answers.answer(Unit) { api.freezer(householdId) }

    override fun plan(targetMl: Int): StateFlow<Resource<ThawPlanResponse>> = answers.answer(targetMl) { api.thawPlan(householdId, targetMl) }

    override fun retry() = answers.reload()

    /** Après un changement : attend le nouveau stock. */
    suspend fun refresh() {
        answers.refresh()
    }
}
