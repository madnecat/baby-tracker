package fr.candelaresi.serelina.app.export

import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.HouseholdExport
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import kotlin.test.assertEquals

// Outils des tests de l'export (B-113).

suspend fun HttpClient.export(who: Someone, format: String, householdId: String = who.householdId): HttpResponse =
    get(ApiPaths.HOUSEHOLD_EXPORT.replace("{householdId}", householdId) + "?format=$format") { withBearer(who.token) }

/** L'export JSON de ce foyer. */
suspend fun HttpClient.exportOf(who: Someone): HouseholdExport {
    val response = export(who, "json")
    assertEquals(200, response.status.value, "export")
    return response.body()
}
