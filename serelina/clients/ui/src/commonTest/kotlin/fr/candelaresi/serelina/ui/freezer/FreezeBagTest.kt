package fr.candelaresi.serelina.ui.freezer

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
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
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException
import kotlinx.serialization.encodeToString

class FreezeBagTest : ModelTest() {
    private val today = LocalDate(2025, 12, 2)
    private val bags = mutableListOf<FreezerBagResponse>()
    private var lost = false

    private val server = FakeServer { request ->
        if (request.method == HttpMethod.Get) {
            return@FakeServer json(ApiJson.encodeToString(FreezerResponse("$today", FreezerSummary(bags.size, 0, null, 0), bags, emptyList(), 14)))
        }
        if (request.method == HttpMethod.Patch) {
            val changes = ApiJson.decodeFromString<UpdateFreezerBagRequest>((request.body as TextContent).text)
            bags[0] = bags[0].copy(quantityMl = changes.quantityMl!!)
            return@FakeServer json(ApiJson.encodeToString(bags[0]))
        }
        val sent = ApiJson.decodeFromString<CreateFreezerBagRequest>((request.body as TextContent).text)
        if (bags.any { it.reference == sent.reference }) return@FakeServer error(HttpStatusCode.Conflict, "FREEZER_REFERENCE_TAKEN")
        val bag = FreezerBagResponse("poche", sent.reference!!, sent.quantityMl, sent.frozenOn!!, sent.expiresOn!!, "frozen")
        bags += bag
        if (lost) throw IOException("coupé")
        json(ApiJson.encodeToString(bag))
    }
    private val model = FreezeBagModel(SerelinaApi(server.client), "foyer", onSaved = {}, onUnseen = {})

    /** Ce que dit Aujourd'hui : il avance dès que la poche est arrivée, même si sa réponse s'est perdue. */
    private val next get() = 13 + bags.size

    private suspend fun save(bag: BagDraft) {
        model.save(bag.toRequest(model.pendingReference ?: next, note = " "))
        await { !model.sending }
    }

    @Test
    fun sans_reponse_la_poche_ne_se_double_pas() = runTest {
        lost = true
        save(BagDraft(120, today))
        assertEquals(ApiProblem.Unreachable, model.problem)
        lost = false
        save(BagDraft(120, today))
        assertNull(model.problem)
        assertEquals(13, model.done?.reference)
        assertEquals(1, bags.size)
    }

    @Test
    fun corrigee_apres_une_reponse_perdue_la_poche_reste_unique() = runTest {
        lost = true
        save(BagDraft(120, today))
        lost = false
        save(BagDraft(150, today))
        assertEquals(150, bags.single().quantityMl)
        assertEquals(13, model.done?.reference)
    }

    @Test
    fun le_numero_pris_par_l_autre_parent_est_un_refus() = runTest {
        bags += FreezerBagResponse("autre", 13, 90, "$today", "2026-04-02", "frozen")
        model.save(BagDraft(120, today).toRequest(13, ""))
        await { !model.sending }
        assertIs<ApiProblem.Refused>(model.problem)
        assertNull(model.done)
    }

    @Test
    fun la_date_limite_suit_le_jour_de_congelation_jusqu_a_ce_qu_on_la_change() {
        val bag = BagDraft(120, today)
        assertEquals(LocalDate(2026, 4, 2), bag.expiry)
        assertEquals(LocalDate(2026, 4, 1), bag.frozenOn(LocalDate(2025, 12, 1), other = false, today).expiry)
        val chosen = bag.copy(expiresOn = LocalDate(2026, 6, 1))
        assertEquals(LocalDate(2026, 6, 1), chosen.frozenOn(LocalDate(2025, 11, 1), other = true, today).expiry)
        assertEquals(LocalDate(2026, 2, 28), bag.copy(frozenOn = LocalDate(2025, 10, 31)).expiry)
    }
}
