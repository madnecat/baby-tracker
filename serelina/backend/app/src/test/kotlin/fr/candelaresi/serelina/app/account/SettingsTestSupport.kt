package fr.candelaresi.serelina.app.account

import fr.candelaresi.serelina.app.auth.PASSWORD
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.DeleteAccountRequest
import fr.candelaresi.serelina.contract.UpdateMeRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse

// Outils des tests des Réglages, de l'export et de la suppression du compte (B-113).

suspend fun HttpClient.updateMe(who: Someone, request: UpdateMeRequest): HttpResponse =
    patch(ApiPaths.ME) { withBearer(who.token); setBody(request) }

suspend fun HttpClient.deleteMe(who: Someone, password: String = PASSWORD): HttpResponse =
    post(ApiPaths.ME_DELETE) { withBearer(who.token); setBody(DeleteAccountRequest(password)) }

suspend fun HttpClient.meStatus(who: Someone): Int = get(ApiPaths.ME) { withBearer(who.token) }.status.value

/** La fiche adulte nommée [displayName], lue par [who]. */
suspend fun HttpClient.adultOf(who: Someone, displayName: String): String =
    householdOf(who).persons.single { it.kind == "adult" && it.displayName == displayName }.id
