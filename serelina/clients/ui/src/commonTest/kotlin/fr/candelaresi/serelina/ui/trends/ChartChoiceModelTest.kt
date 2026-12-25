package fr.candelaresi.serelina.ui.trends

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.DisplayPreferencesBody
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.json
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class ChartChoiceModelTest : ModelTest() {
    private val lea = MePerson("lea", "child", "Léa", "female", birthDate = "2026-09-14", features = listOf("sleep", "breastfeeding", "diapers"))
    private var saved = 0

    private fun FakeServer.sent() = requests.filter { it.method == HttpMethod.Patch }.map { ApiJson.decodeFromString<PatchDisplayPreferencesRequest>((it.body as TextContent).text).trendCharts }

    /** Le choix est celui du compte, pas celui de Léa : son frère a la croissance, elle non. */
    @Test
    fun le_choix_garde_les_graphiques_que_cette_personne_n_a_pas() = runTest {
        val server = FakeServer { json(ApiJson.encodeToString(DisplayPreferencesBody(trendCharts = listOf("growth", "sleep", "nouveau", "diapers")))) }
        val model = ChartChoiceModel(SerelinaApi(server.client), "foyer", lea) { reread() }
        model.show(listOf(TrendKind.Diapers, TrendKind.Sleep))
        await { model.pending == null }
        assertEquals(listOf<List<String>?>(listOf("diapers", "sleep", "growth", "nouveau")), server.sent())
        assertEquals(1, saved)
    }

    @Test
    fun un_choix_qui_ne_part_pas_reste_a_l_ecran_et_se_renvoie() = runTest {
        val server = FakeServer { throw IOException("coupé") }
        val model = ChartChoiceModel(SerelinaApi(server.client), "foyer", lea) { reread() }
        model.show(listOf(TrendKind.Diapers))
        await { model.problem != null }
        assertEquals(ApiProblem.Unreachable, model.problem)
        assertEquals(listOf(TrendKind.Diapers), model.pending)
        assertEquals(0, saved)

        server.answer = { json(ApiJson.encodeToString(DisplayPreferencesBody())) }
        model.retry()
        await { model.pending == null }
        assertNull(model.problem)
        // Rien de choisi jusqu'ici : la croissance d'office de son frère ne disparaît pas.
        assertEquals(listOf<List<String>?>(listOf("diapers", "night_and_naps", "growth")), server.sent())
    }

    /** Sinon « Personnaliser » reviendrait à l'ancien choix, alors que le nouveau est enregistré. */
    @Test
    fun un_choix_enregistre_mais_pas_relu_reste_a_l_ecran() = runTest {
        val server = FakeServer { json(ApiJson.encodeToString(DisplayPreferencesBody())) }
        val model = ChartChoiceModel(SerelinaApi(server.client), "foyer", lea) {
            saved++
            false
        }
        model.show(listOf(TrendKind.Diapers))
        await { saved == 1 }
        assertEquals(listOf(TrendKind.Diapers), model.pending)
    }

    private fun reread(): Boolean {
        saved++
        return true
    }
}
