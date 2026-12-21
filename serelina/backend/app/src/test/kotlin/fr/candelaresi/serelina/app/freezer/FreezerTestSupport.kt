package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.FreezerBagIdsRequest
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.SetFreezerEnabledRequest
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlin.test.assertEquals

// Outils des tests du congélateur (B-110). L'horloge des tests est le 2026-03-29 à 01:30 UTC (FIXED_CLOCK) :
// le 29 mars à Paris, fuseau des foyers de test.

private fun path(template: String, who: Someone, bagId: String? = null, householdId: String = who.householdId) =
    template.replace("{householdId}", householdId).let { if (bagId == null) it else it.replace("{bagId}", bagId) }

suspend fun HttpClient.freezer(who: Someone, householdId: String = who.householdId): HttpResponse =
    get(path(ApiPaths.HOUSEHOLD_FREEZER, who, householdId = householdId)) { withBearer(who.token) }

suspend fun HttpClient.freezerOf(who: Someone): FreezerResponse = freezer(who).body()

suspend fun HttpClient.setFreezer(who: Someone, enabled: Boolean): HttpResponse =
    put(path(ApiPaths.HOUSEHOLD_FREEZER_ENABLED, who)) { withBearer(who.token); setBody(SetFreezerEnabledRequest(enabled)) }

suspend fun HttpClient.freeze(who: Someone, request: CreateFreezerBagRequest, householdId: String = who.householdId): HttpResponse =
    post(path(ApiPaths.HOUSEHOLD_FREEZER_BAGS, who, householdId = householdId)) { withBearer(who.token); setBody(request) }

/** Congèle une poche de [ml] ml et vérifie la réponse `201`. */
suspend fun HttpClient.frozen(who: Someone, ml: Int, reference: Int? = null): FreezerBagResponse {
    val response = freeze(who, CreateFreezerBagRequest(quantityMl = ml, reference = reference))
    assertEquals(201, response.status.value, "congélation")
    return response.body()
}

suspend fun HttpClient.editBag(who: Someone, bagId: String, request: UpdateFreezerBagRequest): HttpResponse =
    patch(path(ApiPaths.HOUSEHOLD_FREEZER_BAG, who, bagId)) { withBearer(who.token); setBody(request) }

suspend fun HttpClient.discard(who: Someone, bagId: String): HttpResponse =
    post(path(ApiPaths.HOUSEHOLD_FREEZER_BAG_DISCARD, who, bagId)) { withBearer(who.token) }

suspend fun HttpClient.thawPlan(who: Someone, targetMl: String): HttpResponse =
    get(path(ApiPaths.HOUSEHOLD_FREEZER_THAW_PLAN, who) + "?targetMl=$targetMl") { withBearer(who.token) }

suspend fun HttpClient.thaw(who: Someone, vararg bagIds: String): HttpResponse =
    post(path(ApiPaths.HOUSEHOLD_FREEZER_THAW, who)) { withBearer(who.token); setBody(FreezerBagIdsRequest(bagIds.toList())) }

suspend fun HttpClient.unthaw(who: Someone, vararg bagIds: String): HttpResponse =
    post(path(ApiPaths.HOUSEHOLD_FREEZER_UNTHAW, who)) { withBearer(who.token); setBody(FreezerBagIdsRequest(bagIds.toList())) }
