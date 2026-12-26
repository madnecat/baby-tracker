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
import fr.candelaresi.serelina.ui.navigation.Panel
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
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

    /** Le stock relu propose d'autres poches : les nôtres étaient bien sorties, n'en sortir aucune de plus. */
    @Test
    fun une_autre_option_apres_une_reponse_perdue_n_en_sort_pas_plus() = runTest {
        val server = lostThenRefused("FREEZER_BAG_NOT_FROZEN", freezer(history = listOf(bag.copy(status = USED))))
        val model = ThawingModel(SerelinaApi(server.client), "foyer", { changed++ }, {})
        model.opened("feuille")
        model.thaw(listOf("a"))
        await { !model.sending }
        model.thaw(listOf("b"))
        await { !model.sending }
        assertEquals(listOf("a"), model.done?.map { it.id })
        assertEquals(1, server.requests.count { it.method == HttpMethod.Post })
    }

    /** Rien n'était sorti, ou une nouvelle feuille : la demande part. */
    @Test
    fun une_autre_poche_dans_une_nouvelle_feuille_part_au_serveur() = runTest {
        val server = lostThenRefused("FREEZER_BAG_NOT_FROZEN", freezer(history = listOf(bag.copy(status = USED))))
        val model = ThawingModel(SerelinaApi(server.client), "foyer", { changed++ }, {})
        model.opened("feuille")
        model.thaw(listOf("a"))
        await { !model.sending }
        model.opened("autre")
        model.thaw(listOf("b"))
        await { !model.sending }
        assertNull(model.done)
        assertEquals(2, server.requests.count { it.method == HttpMethod.Post })
    }

    @Test
    fun une_poche_non_decongelee_se_rouvre_sur_sa_fiche() = runTest {
        val sent = CompletableDeferred<Unit>()
        val server = FakeServer {
            sent.await()
            throw IOException("coupé")
        }
        var unseen: Panel? = null
        val model = ThawingModel(SerelinaApi(server.client), "foyer", { changed++ }, { unseen = it })
        model.opened("fiche")
        model.thaw(listOf("a"), Panel.Bag("a"))
        model.closed("fiche")
        sent.complete(Unit)
        await { unseen != null }
        assertEquals(Panel.Bag("a"), assertIs<Panel.NotSaved>(unseen).form)
    }

    /** Deux numéros déjà pris de suite : le message parle du dernier demandé. */
    @Test
    fun un_second_numero_deja_pris_se_dit_aussi() = runTest {
        val server = FakeServer { error(HttpStatusCode.Conflict, "FREEZER_REFERENCE_TAKEN") }
        val model = BagChangesModel(SerelinaApi(server.client), "foyer", { changed++ }, {})
        for (number in listOf(4, 5)) {
            model.save("a", UpdateFreezerBagRequest(reference = number))
            await { !model.sending }
            assertNotNull(model.problem)
            assertEquals(number, model.reference)
        }
    }
}
