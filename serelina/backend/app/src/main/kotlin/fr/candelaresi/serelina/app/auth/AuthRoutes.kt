package fr.candelaresi.serelina.app.auth

import fr.candelaresi.serelina.app.http.blocking
import fr.candelaresi.serelina.app.http.errors
import fr.candelaresi.serelina.app.http.requiresClientHeader
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.ResendVerificationRequest
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.contract.SignupRequest
import fr.candelaresi.serelina.contract.VerifyEmailRequest
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.jsonSchema
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.openapi.describe
import io.ktor.server.routing.post
import io.ktor.utils.io.ExperimentalKtorApi

/**
 * Les routes « Compte et connexion » (B-103 ; docs/v1/api.md). Le travail est dans [SignupService] et [SessionService] ;
 * ici, seulement HTTP : lire le corps, répondre. Le cookie et le jeton : `SessionHttp.kt` ; `/me` : `MeRoutes.kt`.
 *
 * **Web** : la session n'existe que dans le cookie `__Host-session` (`HttpOnly`, `Secure`, `SameSite=Lax`,
 * `Path=/`, sans `Domain`), jamais dans un corps de réponse. **Apps** : avec l'en-tête `X-Client: android`
 * ou `ios`, la connexion renvoie le jeton dans le corps, et l'app l'envoie dans `Authorization: Bearer`.
 * Si `Authorization` est présent, le cookie est ignoré.
 */
@OptIn(ExperimentalKtorApi::class)
fun Route.authRoutes(signup: SignupService, sessions: SessionService, me: MeService, clientAddress: ClientAddress) {
    post(ApiPaths.AUTH_SIGNUP) {
        val request = call.receive<SignupRequest>()
        val ip = clientAddress.of(call)
        blocking { signup.signup(request, ip) }
        call.respond(HttpStatusCode.Accepted)
    }.describe {
        summary = "Create an account"
        description = "Public. Always answers 202, whether the address already has an account or not. " +
            "Sends the verification e-mail (24 h), or « you already have an account » to a verified address. " +
            "language: fr or en. password: 12 to 1024 characters. healthConsent and termsAccepted: true. " +
            "consentVersion: date of the accepted texts (YYYY-MM-DD), absent from apps before 0.38.0."
        tag("auth")
        requiresClientHeader()
        requestBody { schema = jsonSchema<SignupRequest>() }
        responses {
            HttpStatusCode.Accepted { description = "Accepted: check your mailbox" }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.PASSWORD_TOO_SHORT,
                ErrorCode.CONSENT_REQUIRED,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }

    post(ApiPaths.AUTH_VERIFY_EMAIL) {
        val request = call.receive<VerifyEmailRequest>()
        val ip = clientAddress.of(call)
        val session = blocking { signup.verifyEmail(request, ip) }
        call.respondSession(session, me)
    }.describe {
        summary = "Verify the e-mail address"
        description = "Public. With the token of the e-mail link: verifies the address, creates the household " +
            "with the given timezone, and opens a session (like login). password: the one chosen at signup; " +
            "missing or wrong, the link is not used, and a wrong one counts like a failed login."
        tag("auth")
        requiresClientHeader()
        requestBody { schema = jsonSchema<VerifyEmailRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "Signed in. The token is in the body only for apps (X-Client header)."
                schema = jsonSchema<SessionResponse>()
            }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.INVALID_CREDENTIALS,
                ErrorCode.TOKEN_INVALID,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }

    post(ApiPaths.AUTH_VERIFY_EMAIL_RESEND) {
        val request = call.receive<ResendVerificationRequest>()
        val ip = clientAddress.of(call)
        blocking { signup.resendVerification(request, ip) }
        call.respond(HttpStatusCode.Accepted)
    }.describe {
        summary = "Send the verification e-mail again"
        description = "Public. Always answers 202. At most once a minute per address."
        tag("auth")
        requiresClientHeader()
        requestBody { schema = jsonSchema<ResendVerificationRequest>() }
        responses {
            HttpStatusCode.Accepted { description = "Accepted" }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.VALIDATION_FAILED, ErrorCode.TOO_MANY_ATTEMPTS)
        }
    }

    post(ApiPaths.AUTH_LOGIN) {
        val request = call.receive<LoginRequest>()
        val ip = clientAddress.of(call)
        val session = blocking { sessions.login(request, ip) }
        call.respondSession(session, me)
    }.describe {
        summary = "Sign in"
        description = "Public. EMAIL_NOT_VERIFIED and ACCOUNT_BLOCKED only come after a correct password. " +
            "10 wrong passwords per IP address in 15 minutes, then TOO_MANY_ATTEMPTS."
        tag("auth")
        requiresClientHeader()
        requestBody { schema = jsonSchema<LoginRequest>() }
        responses {
            HttpStatusCode.OK {
                description = "Signed in. The token is in the body only for apps (X-Client header)."
                schema = jsonSchema<SessionResponse>()
            }
            errors(
                ErrorCode.CLIENT_HEADER_MISSING,
                ErrorCode.VALIDATION_FAILED,
                ErrorCode.INVALID_CREDENTIALS,
                ErrorCode.EMAIL_NOT_VERIFIED,
                ErrorCode.ACCOUNT_BLOCKED,
                ErrorCode.TOO_MANY_ATTEMPTS,
            )
        }
    }

    post(ApiPaths.AUTH_LOGOUT) {
        val session = call.session(sessions)
        blocking { sessions.logout(session) }
        call.clearSessionCookie()
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Sign out"
        description = "Signed in. Ends this session."
        tag("auth")
        requiresClientHeader()
        responses {
            HttpStatusCode.NoContent { description = "Signed out" }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED)
        }
    }

    post(ApiPaths.AUTH_LOGOUT_OTHERS) {
        val session = call.session(sessions)
        blocking { sessions.logoutOthers(session) }
        call.respond(HttpStatusCode.NoContent)
    }.describe {
        summary = "Sign out my other devices"
        description = "Signed in. Ends every other session of this account; this one stays open."
        tag("auth")
        requiresClientHeader()
        responses {
            HttpStatusCode.NoContent { description = "Other sessions ended" }
            errors(ErrorCode.CLIENT_HEADER_MISSING, ErrorCode.UNAUTHENTICATED, ErrorCode.ACCOUNT_BLOCKED)
        }
    }
}
