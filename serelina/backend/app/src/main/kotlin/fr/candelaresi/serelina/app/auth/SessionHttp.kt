package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.RequestAccountKey
import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.domain.account.SessionRules
import io.ktor.http.HttpHeaders
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond

// La session côté HTTP, pour toutes les routes connectées. **Web** : la session n'existe que dans le
// cookie `__Host-session`. **Apps** : avec `X-Client: android` ou `ios`, le jeton est dans le corps de la
// réponse de connexion, puis dans `Authorization: Bearer`. Si `Authorization` est présent, le cookie est ignoré.

/**
 * La session de la requête : `Authorization: Bearer` d'abord, sinon le cookie. Sans session valable,
 * `UNAUTHENTICATED`. L'identifiant du compte va ensuite dans le champ `accountId` des logs.
 */
suspend fun ApplicationCall.session(sessions: SessionService): CurrentSession {
    val authorization = request.headers[HttpHeaders.Authorization]
    val token = when {
        authorization != null ->
            authorization.takeIf { it.startsWith("Bearer ", ignoreCase = true) }?.substring(7)?.trim()
                ?: throw unauthenticated()
        else -> request.cookies[ApiHeaders.SESSION_COOKIE]
    }
    val (session, refreshedUntil) = blocking { sessions.authenticate(token) }
    attributes.put(RequestAccountKey, session.accountId)
    // Le web : le cookie suit la nouvelle expiration (90 jours après le dernier usage).
    if (refreshedUntil != null && authorization == null) setSessionCookie(token!!)
    return session
}

private val ApplicationCall.isApp: Boolean
    get() = request.headers[ApiHeaders.CLIENT] in setOf(ApiHeaders.CLIENT_ANDROID, ApiHeaders.CLIENT_IOS)

/** La session ouverte : le jeton dans le corps pour une app, dans le cookie pour le web (jamais les deux). */
internal suspend fun ApplicationCall.respondSession(session: OpenedSession, me: MeService) {
    attributes.put(RequestAccountKey, session.accountId)
    val account = blocking { me.of(session.accountId) }
    if (isApp) {
        respond(SessionResponse(token = session.token, me = account))
    } else {
        setSessionCookie(session.token)
        respond(SessionResponse(token = null, me = account))
    }
}

/** Le cookie dure autant que la session : 90 jours, repoussés quand la session est utilisée. */
private fun ApplicationCall.setSessionCookie(token: String) {
    val maxAge = SessionRules.IDLE_LIFETIME.inWholeSeconds
    // Écrit à la main : les attributs exacts comptent (tests.md, « Cookie et jeton »). Sans `Domain` : `__Host-` l'interdit.
    response.headers.append(HttpHeaders.SetCookie, "${ApiHeaders.SESSION_COOKIE}=$token; Max-Age=$maxAge; Path=/; Secure; HttpOnly; SameSite=Lax")
}

internal fun ApplicationCall.clearSessionCookie() {
    response.headers.append(HttpHeaders.SetCookie, "${ApiHeaders.SESSION_COOKIE}=; Max-Age=0; Path=/; Secure; HttpOnly; SameSite=Lax")
}
