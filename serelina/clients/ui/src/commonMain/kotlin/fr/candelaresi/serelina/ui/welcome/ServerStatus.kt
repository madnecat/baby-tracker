package fr.candelaresi.serelina.ui.welcome

import fr.candelaresi.serelina.contract.VersionResponse
import fr.candelaresi.serelina.ui.api.ApiResult

/** Ce que l'écran sait du serveur. `sealed` : la liste des cas est fermée, le compilateur vérifie qu'on les traite tous. */
internal sealed interface ServerStatus {
    data object Checking : ServerStatus
    data class Reachable(val version: String) : ServerStatus
    data object Unreachable : ServerStatus

    companion object {
        fun of(result: ApiResult<VersionResponse>): ServerStatus = when (result) {
            is ApiResult.Success -> Reachable(result.value.version)
            is ApiResult.Failure -> Unreachable
        }
    }
}
