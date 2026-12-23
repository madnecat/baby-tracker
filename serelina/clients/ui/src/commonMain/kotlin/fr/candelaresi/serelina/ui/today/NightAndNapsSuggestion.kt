package fr.candelaresi.serelina.ui.today

import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.SerelinaApi

/** La clé de la seule suggestion que cette version sait proposer : c'est aussi le nom de la fonction à activer. */
internal const val NIGHT_AND_NAPS = "night_and_naps"

/** La réponse à « Nuit et siestes », proposée une seule fois : le serveur la retient, elle ne revient sur aucun appareil. */
internal class NightAndNapsSuggestion(private val api: SerelinaApi, private val key: PersonKey) {
    suspend fun answer(accept: Boolean): ApiResult<*> = if (accept) enable() else dismiss()

    /** Active la fonction. Qui a composé ses propres Tendances n'y verrait pas le graphique : on l'y ajoute. */
    private suspend fun enable(): ApiResult<*> {
        val enabled = api.setFeature(key.householdId, key.personId, NIGHT_AND_NAPS, true)
        if (enabled is ApiResult.Failure) return enabled
        return changePreferences { known ->
            known.trendCharts?.takeIf { NIGHT_AND_NAPS !in it }
                ?.let { PatchDisplayPreferencesRequest(trendCharts = it + NIGHT_AND_NAPS) }
        }
    }

    private suspend fun dismiss() = changePreferences {
        PatchDisplayPreferencesRequest(dismissedSuggestions = (it.dismissedSuggestions + NIGHT_AND_NAPS).distinct())
    }

    /** [change] : `null` quand il n'y a rien à changer. */
    private suspend fun changePreferences(change: (DisplayPreferencesBody) -> PatchDisplayPreferencesRequest?): ApiResult<*> =
        when (val known = api.displayPreferences(key.householdId)) {
            is ApiResult.Failure -> known
            is ApiResult.Success -> change(known.value)?.let { api.changeDisplayPreferences(key.householdId, it) } ?: known
        }
}
