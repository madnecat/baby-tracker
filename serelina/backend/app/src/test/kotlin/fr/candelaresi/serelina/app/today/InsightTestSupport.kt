package fr.candelaresi.serelina.app.today

import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.PatchDisplayPreferencesRequest
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.MedicationResponse
import fr.candelaresi.serelina.contract.TodayResponse
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlin.test.assertEquals

// Les appels d'Aujourd'hui, des Tendances, du Journal et des préférences d'affichage (B-112), pour les tests.

private fun personRoute(template: String, who: Someone, personId: String) =
    template.replace("{householdId}", who.householdId).replace("{personId}", personId)

suspend fun HttpClient.today(who: Someone, personId: String): HttpResponse =
    get(personRoute(ApiPaths.HOUSEHOLD_PERSON_TODAY, who, personId)) { withBearer(who.token) }

suspend fun HttpClient.todayOf(who: Someone, personId: String): TodayResponse {
    val response = today(who, personId)
    assertEquals(200, response.status.value)
    return response.body()
}

suspend fun HttpClient.trends(who: Someone, personId: String, period: String? = null, chart: String? = null): HttpResponse =
    get(personRoute(ApiPaths.HOUSEHOLD_PERSON_TRENDS, who, personId)) {
        withBearer(who.token)
        period?.let { parameter("period", it) }
        chart?.let { parameter("chart", it) }
    }

suspend fun HttpClient.journalDay(who: Someone, personId: String, date: String? = null, type: String? = null): HttpResponse =
    get(personRoute(ApiPaths.HOUSEHOLD_PERSON_JOURNAL_DAY, who, personId)) {
        withBearer(who.token)
        date?.let { parameter("date", it) }
        type?.let { parameter("type", it) }
    }

suspend fun HttpClient.journalPeriod(who: Someone, personId: String, view: String?, start: String? = null, types: String? = null, measure: String? = null): HttpResponse =
    get(personRoute(ApiPaths.HOUSEHOLD_PERSON_JOURNAL_PERIOD, who, personId)) {
        withBearer(who.token)
        view?.let { parameter("view", it) }
        start?.let { parameter("start", it) }
        types?.let { parameter("types", it) }
        measure?.let { parameter("measure", it) }
    }

private fun preferencesPath(who: Someone) = ApiPaths.HOUSEHOLD_DISPLAY_PREFERENCES.replace("{householdId}", who.householdId)

suspend fun HttpClient.preferences(who: Someone): HttpResponse = get(preferencesPath(who)) { withBearer(who.token) }

suspend fun HttpClient.savePreferences(who: Someone, body: PatchDisplayPreferencesRequest): HttpResponse =
    patch(preferencesPath(who)) { withBearer(who.token); setBody(body) }

/** Une fiche de médicament ajoutée (`201`). */
suspend fun HttpClient.newMedication(who: Someone, personId: String, request: MedicationRequest): MedicationResponse {
    val response = post(personRoute(ApiPaths.HOUSEHOLD_PERSON_MEDICATIONS, who, personId)) { withBearer(who.token); setBody(request) }
    assertEquals(201, response.status.value)
    return response.body()
}
