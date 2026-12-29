package fr.candelaresi.serelina.app.http

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import fr.candelaresi.serelina.app.logging.LogField
import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.CannotTransformContentToTypeException
import io.ktor.server.plugins.PayloadTooLargeException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.response.respond

/**
 * Toutes les erreurs ont le même format, `{code, message, field?}` (api.md, « Erreurs »), et ne
 * contiennent ni pile d'appels, ni message d'exception, ni version de composant.
 */
fun Application.installErrorHandling() {
    install(StatusPages) {
        exception<ApiException> { call, e ->
            call.respondError(e.code, e.message, e.field)
        }
        exception<PayloadTooLargeException> { call, _ -> call.respondTooLarge() }
        // Corps absent, `Content-Type` manquant ou autre que JSON : une requête mal formée, pas une erreur du
        // serveur. Sans ça, elle tombait dans le `Throwable` plus bas (`500` + pile en ERROR à chaque appel, même
        // sans compte sur `login` : un inconnu remplissait les logs d'erreurs), P-15.
        exception<CannotTransformContentToTypeException> { call, _ ->
            call.respondError(ErrorCode.VALIDATION_FAILED, "Request is malformed")
        }
        exception<BadRequestException> { call, e ->
            // Un corps trop gros, sans taille annoncée, arrive parfois emballé dans cette erreur-ci par Ktor.
            if (generateSequence(e.cause) { it.cause }.any { it is PayloadTooLargeException }) return@exception call.respondTooLarge()
            // Corps illisible, paramètre au mauvais format : le message de Ktor recopie ce qu'il a reçu.
            call.respondError(ErrorCode.VALIDATION_FAILED, "Request is malformed")
        }
        exception<Throwable> { call, e ->
            AppLog.error(LogEvent.HTTP_ERROR, e, LogField.ERROR_CODE to ErrorCode.INTERNAL_ERROR.name)
            call.respondError(ErrorCode.INTERNAL_ERROR, "Internal error")
        }
        status(HttpStatusCode.NotFound) { call, _ ->
            call.respondError(ErrorCode.NOT_FOUND, "Not found")
        }
        status(HttpStatusCode.MethodNotAllowed) { call, _ ->
            call.respondError(ErrorCode.METHOD_NOT_ALLOWED, "Method not allowed")
        }
    }
}

private suspend fun ApplicationCall.respondTooLarge() =
    respondError(ErrorCode.REQUEST_TOO_LARGE, "Request body is too large")

suspend fun ApplicationCall.respondError(code: ErrorCode, message: String, field: String? = null) {
    respond(HttpStatusCode.fromValue(code.httpStatus), ApiError(code, message, field))
}
