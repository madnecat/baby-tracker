package fr.candelaresi.serelina.ui.growth

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.PersonKey
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class MeasureFormModelTest : ModelTest() {
    private val asked = GrowthMeasurementRequest("2026-12-20", 5200)
    private val measured = GrowthMeasurementResponse("m", "lea", "2026-12-20", 90, 5200)
    private var changed = 0

    private fun form(server: FakeServer) = MeasureFormModel(SerelinaApi(server.client), PersonKey("foyer", "lea"), onChanged = { changed++ }, onUnseen = {})

    private fun growth(vararg measurements: GrowthMeasurementResponse) = ApiJson.encodeToString(GrowthResponse("2026-09-14", "female", emptyList(), null, measurements.toList()))

    private fun FakeServer.methods() = requests.map { it.method.value }

    private suspend fun lost(server: FakeServer): MeasureFormModel {
        val form = form(server)
        form.save(null, asked)
        await { !form.sending }
        assertEquals(ApiProblem.Unreachable, form.problem)
        return form
    }

    /** Le serveur ne reconnaît pas un second envoi : sans cette recherche, la mesure serait en double. */
    @Test
    fun un_ajout_arrive_sans_reponse_n_est_pas_double() = runTest {
        val server = FakeServer { throw IOException("coupé") }
        val form = lost(server)
        server.answer = { json(growth(measured)) }
        form.save(null, asked)
        await { !form.sending }
        assertEquals("m", form.done)
        assertEquals(listOf("POST", "GET"), server.methods())
        assertEquals(1, changed)
    }

    @Test
    fun un_ajout_perdu_en_route_repart() = runTest {
        val server = FakeServer { throw IOException("coupé") }
        val form = lost(server)
        server.answer = { json(if (it.method == HttpMethod.Get) growth() else ApiJson.encodeToString(measured)) }
        form.save(null, asked)
        await { !form.sending }
        assertEquals("m", form.done)
        assertEquals(listOf("POST", "GET", "POST"), server.methods())
    }

    @Test
    fun un_ajout_arrive_puis_change_se_corrige() = runTest {
        val server = FakeServer { throw IOException("coupé") }
        val form = lost(server)
        server.answer = { json(if (it.method == HttpMethod.Get) growth(measured) else ApiJson.encodeToString(measured.copy(weightG = 5300))) }
        form.save(null, asked.copy(weightG = 5300))
        await { !form.sending }
        assertEquals("m", form.done)
        assertEquals(listOf("POST", "GET", "PUT"), server.methods())
    }

    /** Le premier essai était perdu, le deuxième non : c'est lui qu'il faut retrouver. */
    @Test
    fun tous_les_ajouts_sans_reponse_se_cherchent() = runTest {
        val server = FakeServer { throw IOException("coupé") }
        val form = lost(server)
        server.answer = { if (it.method == HttpMethod.Get) json(growth()) else throw IOException("coupé") }
        val changedSince = asked.copy(weightG = 5300)
        form.save(null, changedSince)
        await { !form.sending }
        server.answer = { json(growth(measured.copy(weightG = 5300))) }
        form.save(null, changedSince)
        await { !form.sending }
        assertEquals("m", form.done)
        assertEquals(listOf("POST", "GET", "POST", "GET"), server.methods())
    }

    @Test
    fun supprimer_une_mesure_deja_supprimee_reussit() = runTest {
        val server = FakeServer { error(HttpStatusCode.NotFound, "NOT_FOUND") }
        val removal = MeasureRemovalModel(SerelinaApi(server.client), PersonKey("foyer", "lea"), onChanged = { changed++ }, onUnseen = {})
        removal.remove("m")
        await { !removal.sending }
        assertEquals("m", removal.done)
    }
}
