package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.ApiException
import fr.candelaresi.serelina.app.http.RequestAccountKey
import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ChangePasswordRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.MeResponse
import fr.candelaresi.serelina.contract.ResendVerificationRequest
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import fr.candelaresi.serelina.domain.account.SessionRules
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.post
import io.ktor.utils.io.ExperimentalKtorApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext

/**
 * Les routes « Compte et connexion » (B-103 ; docs/v1/api.md). Le travail est dans [AccountService] ;
 * ici, seulement HTTP : lire le corps, le cookie ou le jeton, répondre.
 *
 * **Web** : la session n'existe que dans le cookie `__Host-session` (`HttpOnly`, `Secure`, `SameSite=Lax`,
 * `Path=/`, sans `Domain`), jamais dans un corps de réponse. **Apps** : avec l'en-tête `X-Client: android`
 * ou `ios`, la connexion renvoie le jeton dans le corps, et l'app l'envoie dans `Authorization: Bearer`.
 * Si `Authorization` est présent, le cookie est ignoré.
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.authRoutes(accounts: AccountService, clientAddress: ClientAddress) {
    post(ApiPaths.AUTH_SIGNUP) {
        val request = call.receive<SignupRequest>()
        val ip = clientAddress.of(call)
        blocking { accounts.signup(request, ip) }
        call.respond(HttpStatusCode.Accepted)
    }.describe {
        summary = "Create an account"
        description = "Public. Always answers 202, whether the address already has an account or not. " +
            "Sends the verification e-mail (24 h), or « you already have an account » to a verified address."
        tag("auth")
        requestBody { schema = jsonSchema<SignupRequest>() }
        responses {
            HttpStatusCode.Accepted { description = "Accepted: check your mailbox" }
            errors(ErrorCode.VALIDATION_FAILED, ErrorCode.PASSWORD_TOO_SHORT, ErrorCode.CONSENT_REQUIRED, ErrorCode.TOO_MANY_ATTEMPTS)
        }
    }

    post(ApiPaths.AUTH_VERIFY_EMAIL) {
        val request = call.receive<VerifyEmailRequest>()
        when (val session = blocking { accounts.verifyEmail(request) }) {
            null -> call.respond(SessionResponse(signInRequired = true))
            else -> call.respondSession(session)
        }
    }.describe {
        summary = "Verify the e-mail address"
        description = "Public. With the token of the e-mail link: verifies the address, creates the household " +
            "with the given timezone, and opens a session (like login). If the address was signed up again " +
            "before it was verified, no session: signInRequired is true and the parent signs in with the password."
        tag("auth")
        requestBody { schema = jsonSchema<VerifyEmailRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "Signed in. The token is in the body only for apps (X-Client header)."
                schema = jsonSchema<SessionResponse>()
            }
            errors(ErrorCode.VALIDATION_FAILED, ErrorCode.TOKEN_INVALID, ErrorCode.ACCOUNT_BLOCKED)
        }
    }

    post(ApiPaths.AUTH_VERIFY_EMAIL_RESEND) {
        val request = call.receive<ResendVerificationRequest>()
        val ip = clientAddress.of(call)
        blocking { accounts.resendVerification(request, ip) }
        call.respond(HttpStatusCode.Accepted)
    }.describe {
        summary = "Send the verification e-mail again"
        description = "Public. Always answers 202. At most once a minute per address."
        tag("auth")
        requestBody { schema = jsonSchema<ResendVerificationRequest>() }
        responses {
            HttpStatusCode.Accepted { description = "Accepted" }
            errors(ErrorCode.VALIDATION_FAILED, ErrorCode.TOO_MANY_ATTEMPTS)
        }
    }

    post(ApiPaths.AUTH_LOGIN) {
        val request = call.receive<LoginRequest>()
        val ip = clientAddress.of(call)
        val session = blocking { accounts.login(request, ip) }
        call.respondSession(session)
    }.describe {
        summary = "Sign in"
        description = "Public. EMAIL_NOT_VERIFIED and ACCOUNT_BLOCKED only come after a correct password. " +
            "10 wrong passwords per IP address in 15 minutes, then TOO_MANY_ATTEMPTS."
        tag("auth")
        requestBody { schema = jsonSchema<LoginRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "Signed in. The token is in the body only for apps (X-Client header)."
                schema = jsonSchema<SessionResponse>()
            }
            errors(
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.INVALID_CREDENTIALS,
                ErrorCode.EMAIL_NOT_VERIFIED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }

    post(ApiPaths.AUTH_LOGOUT) {
        val session = call.session(accounts)
        blocking { accounts.logout(session) }
        call.clearSessionCookie()
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Sign out"
        description = "Signed in. Ends this session."
        tag("auth")
        responses {
            HttpStatusCode.NoContent { description = "Signed out" }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED)
        }
    }

    post(ApiPaths.AUTH_LOGOUT_OTHERS) {
        val session = call.session(accounts)
        blocking { accounts.logoutOthers(session) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Sign out my other devices"
        description = "Signed in. Ends every other session of this account; this one stays open."
        tag("auth")
        responses {
            HttpStatusCode.NoContent { description = "Other sessions ended" }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED)
        }
    }

    get(ApiPaths.ME) {
        val session = call.session(accounts)
        call.respond(blocking { accounts.me(session.accountId) })
    }.describe {
        summary = "My account"
        description = "Signed in. The account, its household and the persons it may see (children only for a caregiver)."
        tag("account")
        responses {
            HttpStatusCode.OK {
                description = "The account"
                schema = jsonSchema<MeResponse>()
            }
            errors(ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED)
        }
    }

    post(ApiPaths.ME_PASSWORD) {
        val session = call.session(accounts)
        val request = call.receive<ChangePasswordRequest>()
        blocking { accounts.changePassword(session, request) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Change my password"
        description = "Signed in. Current password, then the new one. Ends the other sessions; this one stays open. " +
            "5 wrong current passwords per account in 15 minutes, then TOO_MANY_ATTEMPTS."
        tag("account")
        requestBody { schema = jsonSchema<ChangePasswordRequest>() }
        responses {
            HttpStatusCode.NoContent { description = "Password changed" }
            errors(
                ErrorCode.UNAUTHENTICATED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.PASSWORD_TOO_SHORT,
                ErrorCode.CURRENT_PASSWORD_WRONG,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }
}

/** Les réponses d'erreur possibles d'une route, pour la page `/docs`. */
@OptIn(ExperimentalKtorApi::class)
private fun io.ktor.openapi.Responses.Builder.errors(vararg codes: ErrorCode) {
    codes.groupBy { it.httpStatus }.forEach { (status, list) ->
        val code = HttpStatusCode.fromValue(status)
        code {
            description = list.joinToString(", ") { it.name }
            schema = jsonSchema<ApiError>()
        }
    }
}

/** Le travail bloquant (base, Argon2id) hors des fils de Ktor. */
private suspend fun <T> blocking(block: () -> T): T = withContext(Dispatchers.IO + MDCContext()) { block() }

/**
 * La session de la requête : `Authorization: Bearer` d'abord, sinon le cookie. Sans session valable,
 * `UNAUTHENTICATED`. L'identifiant du compte va ensuite dans le champ `accountId` des logs.
 */
suspend fun ApplicationCall.session(accounts: AccountService): AccountService.CurrentSession {
    val authorization = request.headers[HttpHeaders.Authorization]
    val token = when {
        authorization != null ->
            authorization.takeIf { it.startsWith("Bearer ", ignoreCase = true) }?.substring(7)?.trim()
                ?: throw ApiException(ErrorCode.UNAUTHENTICATED, "Not signed in")
        else -> request.cookies[ApiHeaders.SESSION_COOKIE]
    }
    val (session, refreshedUntil) = withContext(Dispatchers.IO + MDCContext()) { accounts.authenticate(token) }
    attributes.put(RequestAccountKey, session.accountId)
    // Le web : le cookie suit la nouvelle expiration (90 jours après le dernier usage).
    if (refreshedUntil != null && authorization == null) setSessionCookie(token!!)
    return session
}

private val ApplicationCall.isApp: Boolean
    get() = request.headers[ApiHeaders.CLIENT] in setOf(ApiHeaders.CLIENT_ANDROID, ApiHeaders.CLIENT_IOS)

/** La session ouverte : le jeton dans le corps pour une app, dans le cookie pour le web (jamais les deux). */
private suspend fun ApplicationCall.respondSession(session: AccountService.OpenedSession) {
    attributes.put(RequestAccountKey, session.accountId)
    if (isApp) {
        respond(SessionResponse(token = session.token, me = session.me))
    } else {
        setSessionCookie(session.token)
        respond(SessionResponse(token = null, me = session.me))
    }
}

/** Le cookie dure autant que la session : 90 jours, repoussés quand la session est utilisée. */
private fun ApplicationCall.setSessionCookie(token: String) {
    val maxAge = SessionRules.IDLE_LIFETIME.inWholeSeconds
    // Écrit à la main : les attributs exacts comptent (tests.md, « Cookie et jeton »). Sans `Domain` : `__Host-` l'interdit.
    response.headers.append(HttpHeaders.SetCookie, "${ApiHeaders.SESSION_COOKIE}=$token; Max-Age=$maxAge; Path=/; Secure; HttpOnly; SameSite=Lax")
}

private fun ApplicationCall.clearSessionCookie() {
    response.headers.append(HttpHeaders.SetCookie, "${ApiHeaders.SESSION_COOKIE}=; Max-Age=0; Path=/; Secure; HttpOnly; SameSite=Lax")
}
