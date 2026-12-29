package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.auth.PASSWORD
import fr.candelaresi.serelina.app.auth.appToken
import fr.candelaresi.serelina.app.auth.signup
import fr.candelaresi.serelina.app.auth.signupRequest
import fr.candelaresi.serelina.app.auth.uniqueEmail
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.CreateInvitationRequest
import fr.candelaresi.serelina.contract.CreateInvitationResponse
import fr.candelaresi.serelina.contract.HouseholdResponse
import fr.candelaresi.serelina.contract.InvitationTokenRequest
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.contract.UpdateHouseholdRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlin.test.assertEquals

// Outils des tests du foyer (B-105). Données fictives : prénoms d'une liste fixe, adresses en @example.test.

/** Un compte connecté (jeton d'app), avec son foyer. */
data class Someone(val token: String, val accountId: String, val householdId: String)

/** Inscription (avec une invitation éventuelle), puis lien de confirmation : un compte confirmé et connecté. */
suspend fun HttpClient.someone(
    mailbox: InMemoryEmailSender,
    displayName: String = "Alix",
    invitationToken: String? = null,
    timezone: String = "Europe/Paris",
): Someone {
    val email = uniqueEmail(displayName.lowercase())
    assertEquals(202, signup(signupRequest(email, displayName = displayName).copy(invitationToken = invitationToken)).status.value)
    mailbox.awaitEmail(email)
    val response = post(ApiPaths.AUTH_VERIFY_EMAIL) {
        header(ApiHeaders.CLIENT, ApiHeaders.CLIENT_ANDROID)
        setBody(VerifyEmailRequest(token = mailbox.lastTokenFor(email), timezone = timezone, password = PASSWORD))
    }
    assertEquals(200, response.status.value, "lien de confirmation")
    val me = response.body<SessionResponse>().me
    return Someone(response.appToken(), me.id, checkNotNull(me.household).id)
}

fun householdPath(householdId: String) = ApiPaths.HOUSEHOLD.replace("{householdId}", householdId)

fun memberPath(householdId: String, accountId: String) =
    ApiPaths.HOUSEHOLD_MEMBER.replace("{householdId}", householdId).replace("{accountId}", accountId)

fun invitationsPath(householdId: String) = ApiPaths.HOUSEHOLD_INVITATIONS.replace("{householdId}", householdId)

fun invitationPath(householdId: String, invitationId: String) =
    ApiPaths.HOUSEHOLD_INVITATION.replace("{householdId}", householdId).replace("{invitationId}", invitationId)

/** Le jeton d'un lien d'invitation (après `#token=`). */
val CreateInvitationResponse.token: String get() = url.substringAfter("#token=")

suspend fun HttpClient.me(who: Someone): MeResponse = get(ApiPaths.ME) { withBearer(who.token) }.body()

suspend fun HttpClient.household(who: Someone, householdId: String = who.householdId): HttpResponse =
    get(householdPath(householdId)) { withBearer(who.token) }

suspend fun HttpClient.householdOf(who: Someone): HouseholdResponse {
    val response = household(who)
    assertEquals(200, response.status.value)
    return response.body()
}

suspend fun HttpClient.updateHousehold(who: Someone, request: UpdateHouseholdRequest, householdId: String = who.householdId): HttpResponse =
    patch(householdPath(householdId)) { withBearer(who.token); setBody(request) }

suspend fun HttpClient.invite(who: Someone, role: String, householdId: String = who.householdId): HttpResponse =
    post(invitationsPath(householdId)) { withBearer(who.token); setBody(CreateInvitationRequest(role)) }

suspend fun HttpClient.newInvitation(who: Someone, role: String): CreateInvitationResponse {
    val response = invite(who, role)
    assertEquals(201, response.status.value)
    return response.body()
}

suspend fun HttpClient.inspect(token: String): HttpResponse =
    post(ApiPaths.INVITATIONS_INSPECT) { setBody(InvitationTokenRequest(token)) }

suspend fun HttpClient.accept(who: Someone, token: String): HttpResponse =
    post(ApiPaths.INVITATIONS_ACCEPT) { withBearer(who.token); setBody(InvitationTokenRequest(token)) }

suspend fun HttpClient.removeMember(who: Someone, target: String, householdId: String = who.householdId): HttpResponse =
    delete(memberPath(householdId, target)) { withBearer(who.token) }

/** [inviter] invite avec [role], [invitee] accepte : il est alors membre du foyer de [inviter]. */
suspend fun HttpClient.join(inviter: Someone, invitee: Someone, role: String): Someone {
    val invitation = newInvitation(inviter, role)
    assertEquals(200, accept(invitee, invitation.token).status.value, "acceptation")
    return invitee.copy(householdId = inviter.householdId)
}

/** Corriger le rôle de [member] : [parent] le retire, puis le réinvite avec [role] (le rôle ne change jamais, B-119). */
suspend fun HttpClient.reinvite(parent: Someone, member: Someone, role: String): Someone {
    assertEquals(204, removeMember(parent, member.accountId).status.value, "retrait")
    return join(parent, member, role)
}
