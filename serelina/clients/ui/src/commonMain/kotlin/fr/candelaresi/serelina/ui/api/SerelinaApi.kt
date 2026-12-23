package fr.candelaresi.serelina.ui.api

import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.VersionResponse

/**
 * Les appels à l'API, un par route du contrat (docs/v1/api.md). Chaque carte d'écran ajoute les siens : une ligne chacun.
 *
 * Ceux qui ouvrent ou ferment la session sont dans [AccountSession].
 */
internal class SerelinaApi(private val client: ApiClient) {
    /** Sans connexion. `suspend` se lit comme `async` en C#. */
    suspend fun version(): ApiResult<VersionResponse> = client.get(ApiPaths.VERSION)

    /** Parents seulement. */
    suspend fun household(householdId: String): ApiResult<HouseholdResponse> = client.get(ApiPaths.HOUSEHOLD.with(householdId))
}
