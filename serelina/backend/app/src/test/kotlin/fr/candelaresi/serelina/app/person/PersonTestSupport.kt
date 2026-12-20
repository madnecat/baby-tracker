package fr.candelaresi.serelina.app.person

import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.BirthRequest
import fr.candelaresi.serelina.contract.CreateChildRequest
import fr.candelaresi.serelina.contract.MePerson
import fr.candelaresi.serelina.contract.SetFeatureRequest
import fr.candelaresi.serelina.contract.UpdateChildRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlin.test.assertEquals

// Outils des tests des enfants et des fonctions (B-106). Données fictives ; l'horloge des tests est le
// 2026-03-29 à 01:30 UTC (FIXED_CLOCK) : le 29 mars à Paris, encore le 28 à Los Angeles.

fun personsPath(householdId: String) = ApiPaths.HOUSEHOLD_PERSONS.replace("{householdId}", householdId)

fun personPath(householdId: String, personId: String) =
    ApiPaths.HOUSEHOLD_PERSON.replace("{householdId}", householdId).replace("{personId}", personId)

suspend fun HttpClient.addChild(who: Someone, request: CreateChildRequest, householdId: String = who.householdId): HttpResponse =
    post(personsPath(householdId)) { withBearer(who.token); setBody(request) }

/** Un enfant ajouté (`201`). Par défaut Léa, née le 12 janvier 2026. */
suspend fun HttpClient.newChild(
    who: Someone,
    request: CreateChildRequest = CreateChildRequest(displayName = "Léa", birthDate = "2026-01-12", sex = "female"),
): MePerson {
    val response = addChild(who, request)
    assertEquals(201, response.status.value)
    return response.body()
}

suspend fun HttpClient.editChild(who: Someone, personId: String, request: UpdateChildRequest, householdId: String = who.householdId): HttpResponse =
    patch(personPath(householdId, personId)) { withBearer(who.token); setBody(request) }

suspend fun HttpClient.birth(who: Someone, personId: String, request: BirthRequest, householdId: String = who.householdId): HttpResponse =
    post(ApiPaths.HOUSEHOLD_PERSON_BIRTH.replace("{householdId}", householdId).replace("{personId}", personId)) {
        withBearer(who.token)
        setBody(request)
    }

suspend fun HttpClient.deleteChild(who: Someone, personId: String, householdId: String = who.householdId): HttpResponse =
    delete(personPath(householdId, personId)) { withBearer(who.token) }

suspend fun HttpClient.setFeature(
    who: Someone,
    personId: String,
    feature: String,
    enabled: Boolean,
    householdId: String = who.householdId,
): HttpResponse =
    put(
        ApiPaths.HOUSEHOLD_PERSON_FEATURE.replace("{householdId}", householdId).replace("{personId}", personId).replace("{feature}", feature),
    ) { withBearer(who.token); setBody(SetFeatureRequest(enabled)) }
