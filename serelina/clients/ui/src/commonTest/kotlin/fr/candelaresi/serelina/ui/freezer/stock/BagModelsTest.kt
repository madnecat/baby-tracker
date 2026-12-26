package fr.candelaresi.serelina.ui.freezer.stock

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.FreezerSummary
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import fr.candelaresi.serelina.ui.ModelTest
import fr.candelaresi.serelina.ui.api.ApiProblem
import fr.candelaresi.serelina.ui.api.FakeServer
import fr.candelaresi.serelina.ui.api.SerelinaApi
import fr.candelaresi.serelina.ui.api.error
import fr.candelaresi.serelina.ui.api.json
import fr.candelaresi.serelina.ui.freezer.BagDraft
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException

class BagModelsTest : ModelTest() {
    private val bag = FreezerBagResponse("a", 3, 100, "2025-08-02", "2025-12-02", "frozen")
    private var changed = 0

    private fun freezer(bags: List<FreezerBagResponse> = emptyList(), history: List<FreezerBagResponse> = emptyList()) =
        ApiJson.encodeToString(FreezerResponse("2025-12-02", FreezerSummary(bags.size, 0, null, 0), bags, history, 4))

    /** La demande arrive, sa réponse se perd ; au second essai, le serveur refuse, et le stock dit [found]. */
    private fun lostThenRefused(code: String, found: String): FakeServer {
        var posts = 0
        return FakeServer {
            when {
                it.method == HttpMethod.Get -> json(found)
                ++posts == 1 -> throw IOException("coupé")
                else -> error(HttpStatusCode.Conflict, code)
            }
        }
    }

    @Test
    fun decongeler_sans_reponse_puis_reessayer_reussit() = runTest {
        val server = lostThenRefused("FREEZER_BAG_NOT_FROZEN", freezer(history = listOf(bag.copy(status = USED))))
        val model = ThawingModel(SerelinaApi(server.client), "foyer", { changed++ }, {})
        model.thaw(listOf("a"))
        await { !model.sending }
        assertEquals(ApiProblem.Unreachable, model.problem)
        model.thaw(listOf("a"))
        await { !model.sending }
        assertEquals(listOf("a"), model.done?.map { it.id })
        assertEquals(1, changed)
    }

    /** Quelqu'un d'autre a pris la poche : ce n'est pas notre essai qui a réussi. */
    @Test
    fun decongeler_une_poche_deja_partie_est_refuse() = runTest {
        val server = FakeServer { error(HttpStatusCode.Conflict, "FREEZER_BAG_NOT_FROZEN") }
        val model = ThawingModel(SerelinaApi(server.client), "foyer", { changed++ }, {})
        model.thaw(listOf("a"))
        await { !model.sending }
        assertNull(model.done)
        assertNotNull(model.problem)
        assertEquals(1, server.requests.size)
        assertEquals(1, changed)
    }

    @Test
    fun jeter_sans_reponse_puis_reessayer_reussit() = runTest {
        val server = lostThenRefused("FREEZER_BAG_NOT_FROZEN", freezer(history = listOf(bag.copy(status = DISCARDED))))
        val model = BagDiscardModel(SerelinaApi(server.client), "foyer", { changed++ }, {})
        model.discard("a")
        await { !model.sending }
        model.discard("a")
        await { !model.sending }
        assertNotNull(model.done)
    }

    @Test
    fun annuler_sans_reponse_puis_reessayer_reussit() = runTest {
        val server = lostThenRefused("FREEZER_UNDO_UNAVAILABLE", freezer(bags = listOf(bag)))
        val model = ThawUndoModel(SerelinaApi(server.client), "foyer") { changed++ }
        model.undo(listOf("a"))
        await { !model.sending }
        model.undo(listOf("a"))
        await { !model.sending }
        assertNotNull(model.done)
    }

    @Test
    fun la_date_limite_choisie_reste_celle_calculee_suit_la_congelation() {
        val today = LocalDate(2025, 12, 1)
        val moved = LocalDate(2025, 8, 10)
        assertEquals("2025-12-10", BagDraft.of(bag).frozenOn(moved, other = true, today).toChanges(3, "").expiresOn)
        assertEquals("2025-12-20", BagDraft.of(bag.copy(expiresOn = "2025-12-20")).frozenOn(moved, other = true, today).toChanges(3, "").expiresOn)
    }

    @Test
    fun une_poche_non_touchee_se_renvoie_telle_quelle() =
        assertEquals(UpdateFreezerBagRequest(100, "2025-08-02", "2025-12-02", 3, ""), BagDraft.of(bag).toChanges(bag.reference, " "))
}
