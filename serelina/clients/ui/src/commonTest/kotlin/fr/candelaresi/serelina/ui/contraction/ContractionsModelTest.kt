package fr.candelaresi.serelina.ui.contraction

import fr.candelaresi.serelina.contract.ContractionResponse
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.AccountSession
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.live.LiveSocket
import fr.candelaresi.serelina.ui.live.LiveUpdates
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

private object NoSocket : LiveSocket {
    override suspend fun listen(householdId: String, onNotice: suspend (LiveNotice) -> Unit) = Unit
}

class ContractionsModelTest : ModelTest() {
    private val held = CompletableDeferred<Unit>()
    private var lost = false
    private var refreshed = 0
    private val server = FakeServer {
        held.await()
        if (lost) throw IOException("coupé")
        // La réponse n'est pas lue ici : seul compte ce qui est parti.
        error(HttpStatusCode.NotFound, "NOT_FOUND")
    }
    private val model = ContractionsModel(SerelinaApi(server.client), LiveUpdates(AccountSession(server.client), NoSocket), PersonKey("foyer", "maman")) { refreshed++ }
    private val contraction = ContractionResponse("c", "2026-12-20T10:00:00Z", "2026-12-20T10:01:00Z", 60, intensity = "mild")

    private fun bodies() = server.requests.map { (it.body as TextContent).text }

    @Test
    fun se_raviser_pendant_l_envoi_n_envoie_ensuite_que_le_dernier_choix() = runTest {
        model.choose("c", Intensity.Mild)
        await { server.requests.size == 1 }
        model.choose("c", Intensity.Moderate)
        model.choose("c", null)
        // Affiché tout de suite, avant la réponse.
        assertNull(model.intensityOf(contraction))
        held.complete(Unit)
        awaitIdle(model, loops = 0)
        assertEquals(listOf("""{"details":{"intensity":"mild"}}""", """{"details":{"intensity":null}}"""), bodies())
        assertEquals(Intensity.Mild, model.intensityOf(contraction))
    }

    /** L'autre parent l'a annulée entre-temps. */
    @Test
    fun une_contraction_effacee_ailleurs_n_est_pas_un_echec() = runTest {
        held.complete(Unit)
        model.choose("c", Intensity.Strong)
        awaitIdle(model, loops = 0)
        assertNull(model.refused)
        assertEquals(1, refreshed)
    }

    @Test
    fun sans_reseau_l_ecran_le_dit() = runTest {
        held.complete(Unit)
        lost = true
        model.choose("c", Intensity.Strong)
        awaitIdle(model, loops = 0)
        assertEquals(ApiProblem.Unreachable, model.refused)
    }
}
