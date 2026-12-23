package fr.candelaresi.serelina.ui.welcome

import fr.candelaresi.serelina.contract.VersionResponse
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import kotlin.test.Test
import kotlin.test.assertEquals

class ServerStatusTest {
    @Test
    fun le_serveur_repond_ou_non() {
        assertEquals(ServerStatus.Reachable("1.2.3"), ServerStatus.of(ApiResult.Success(VersionResponse("1.2.3", ""))))
        assertEquals(ServerStatus.Unreachable, ServerStatus.of(ApiResult.Failure(ApiProblem.Unreachable)))
    }
}
