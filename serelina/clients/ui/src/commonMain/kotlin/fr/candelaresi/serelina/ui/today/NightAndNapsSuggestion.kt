package fr.candelaresi.serelina.ui.today

import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.ui.api.ApiResult
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import kotlinx.datetime.plus

/** La clé de la seule suggestion que cette version sait proposer : c'est aussi le nom de la fonction à activer. */
internal const val NIGHT_AND_NAPS = "night_and_naps"

/** La réponse à « Nuit et siestes », proposée une seule fois : le serveur la retient, elle ne revient sur aucun appareil. */
internal class NightAndNapsSuggestion(private val api: SerelinaApi, private val key: PersonKey) {
    suspend fun answer(accept: Boolean): ApiResult<*> = if (accept) enable() else dismiss()

    /** Active la fonction. Qui a composé ses propres Tendances n'y verrait pas le graphique : on l'y ajoute. */
    private suspend fun enable(): ApiResult<*> {
        val enabled = api.setFeature(key.householdId, key.personId, NIGHT_AND_NAPS, true)
        if (enabled is ApiResult.Failure) return enabled
        // La fonction est activée : ne pas pouvoir ranger la suggestion n'est pas un échec du bouton.
        answered { known -> known.trendCharts?.takeIf { it.isNotEmpty() && NIGHT_AND_NAPS !in it }?.plus(NIGHT_AND_NAPS) }
        return enabled
    }

    private suspend fun dismiss() = answered { null }

    /** Répondue, elle ne revient pas, même si la fonction est retirée plus tard. [charts] : les Tendances à changer, ou `null`. */
    private suspend fun answered(charts: (DisplayPreferencesBody) -> List<String>?): ApiResult<*> =
        when (val known = api.displayPreferences(key.householdId)) {
            is ApiResult.Failure -> known
            is ApiResult.Success -> api.changeDisplayPreferences(
                key.householdId,
                PatchDisplayPreferencesRequest(
                    trendCharts = charts(known.value),
                    dismissedSuggestions = (known.value.dismissedSuggestions + NIGHT_AND_NAPS).distinct(),
                ),
            )
        }
}
