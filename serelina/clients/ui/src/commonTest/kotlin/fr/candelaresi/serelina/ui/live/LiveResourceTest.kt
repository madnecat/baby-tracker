package fr.candelaresi.serelina.ui.live

import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LiveKind
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.ApiResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class LiveResourceTest {
    private val notices = MutableSharedFlow<LiveNotice>()
    private var loads = 0

    private fun TestScope.resource(load: suspend () -> ApiResult<Int> = { ApiResult.Success(++loads) }) =
        LiveResource(backgroundScope, notices, { it.kind == LiveKind.FREEZER }, load = load).also { runCurrent() }

    @Test
    fun charge_d_office_puis_a_chaque_avis_qui_le_concerne() = runTest {
        val resource = resource()
        assertEquals(Resource(1), resource.state.value)
        notices.emit(LiveNotice(LiveKind.EVENT))
        runCurrent()
        assertEquals(Resource(1), resource.state.value)
        notices.emit(LiveNotice(LiveKind.FREEZER))
        runCurrent()
        assertEquals(Resource(2), resource.state.value)
        // Une connexion rouverte : des avis ont pu manquer.
        notices.emit(LiveNotice(LiveKind.READY))
        runCurrent()
        assertEquals(Resource(3), resource.state.value)
    }

    @Test
    fun une_rafale_d_avis_ne_recharge_qu_une_fois_de_plus() = runTest {
        resource {
            loads++
            delay(1_000)
            ApiResult.Success(loads)
        }
        repeat(10) { notices.emit(LiveNotice(LiveKind.FREEZER)) }
        testScheduler.advanceTimeBy(10_000)
        assertEquals(2, loads)
    }

    @Test
    fun un_echec_garde_la_derniere_reponse() = runTest {
        var online = false
        val resource = resource { if (online) ApiResult.Success(7) else ApiResult.Failure(ApiProblem.Unreachable) }
        assertEquals(Resource(problem = ApiProblem.Unreachable), resource.state.value)
        online = true
        resource.reload()
        runCurrent()
        assertEquals(Resource(7), resource.state.value)
        online = false
        resource.reload()
        runCurrent()
        assertEquals(Resource(7, ApiProblem.Unreachable), resource.state.value)
    }

    @Test
    fun un_droit_perdu_efface_la_derniere_reponse() = runTest {
        val forbidden = ApiProblem.Refused(ErrorCode.FORBIDDEN_ROLE, 403)
        var allowed = true
        val resource = resource { if (allowed) ApiResult.Success(7) else ApiResult.Failure(forbidden) }
        allowed = false
        resource.reload()
        runCurrent()
        assertEquals(Resource(problem = forbidden), resource.state.value)
    }
}
