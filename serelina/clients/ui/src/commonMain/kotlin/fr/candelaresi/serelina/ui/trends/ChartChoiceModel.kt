package fr.candelaresi.serelina.ui.trends

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.problem
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

/** Enregistre les graphiques choisis. [onSaved] : relit les Tendances, avec le nouvel ordre ; faux si elles n'ont pas répondu. */
internal class ChartChoiceModel(
    private val api: SerelinaApi,
    private val householdId: String,
    private val person: MePerson,
    private val onSaved: suspend () -> Boolean,
) : ViewModel(), ChartChoice {
    override var pending by mutableStateOf<List<TrendKind>?>(null)
        private set
    override var problem by mutableStateOf<ApiProblem?>(null)
        private set

    /** Une seule place : dix gestes pendant un envoi n'en font qu'un de plus, avec le dernier choix. */
    private val changes = Channel<Unit>(Channel.CONFLATED)

    init {
        viewModelScope.launch { for (change in changes) pending?.let { save(it) } }
    }

    override fun show(kinds: List<TrendKind>) {
        pending = kinds
        changes.trySend(Unit)
    }

    override fun retry() {
        changes.trySend(Unit)
    }

    private suspend fun save(kinds: List<TrendKind>) {
        val known = api.displayPreferences(householdId)
        val result = if (known is ApiResult.Success) {
            val request = PatchDisplayPreferencesRequest(trendCharts = kinds.map { it.code } + (known.value.trendCharts?.ifEmpty { null } ?: FromTheServer).filter(::elsewhere))
            api.changeDisplayPreferences(householdId, request)
        } else known
        problem = result.problem
        if (result !is ApiResult.Success) return
        // Pas relues : l'ancien ordre est encore dans les Tendances, « Personnaliser » garde le nouveau.
        if (onSaved() && pending === kinds) pending = null
    }

    /** Le choix vaut pour toutes les personnes du compte : celui-ci n'existe pas pour celle-ci, il ne doit pas disparaître pour les autres. */
    private fun elsewhere(code: String) = TrendKind.of(code)?.existsFor(person) != true

    private companion object {
        /** Ce que montre le serveur à un compte qui n'a encore rien choisi (« trendCharts », docs/v1/api.md). */
        val FromTheServer = listOf(TrendKind.Sleep, TrendKind.NightAndNaps, TrendKind.Feeds, TrendKind.Diapers, TrendKind.Growth).map { it.code }
    }
}
