package fr.candelaresi.serelina.app.http

import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.http.HttpStatusCode
import io.ktor.openapi.GenericElement
import io.ktor.openapi.JsonSchema
import io.ktor.openapi.JsonType
import io.ktor.openapi.Operation
import io.ktor.openapi.jsonSchema
import io.ktor.utils.io.ExperimentalKtorApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.slf4j.MDCContext
import kotlinx.coroutines.withContext

// Les outils communs à tous les fichiers de routes.

/** Les réponses d'erreur possibles d'une route, pour la page `/docs`. */
@OptIn(ExperimentalKtorApi::class)
fun io.ktor.openapi.Responses.Builder.errors(vararg codes: ErrorCode) {
    codes.groupBy { it.httpStatus }.forEach { (status, list) ->
        val code = HttpStatusCode.fromValue(status)
        code {
            description = list.joinToString(", ") { it.name }
            schema = jsonSchema<ApiError>()
        }
    }
}

/**
 * Une route qui écrit (tout sauf GET) : l'en-tête `X-Requested-With: serelina` est obligatoire
 * (`RequestProtection.kt`, sinon `403 CLIENT_HEADER_MISSING`). Déclaré ici pour que la page `/docs`
 * l'envoie d'elle-même : sa valeur par défaut est déjà remplie dans « Try it out ».
 * La route met aussi `ErrorCode.CLIENT_HEADER_MISSING` dans ses `errors(…)` (vérifié par ApiDocsTest).
 */
fun Operation.Builder.requiresClientHeader() {
    parameters {
        header(ApiHeaders.REQUESTED_WITH) {
            required = true
            description = "Always ${ApiHeaders.REQUESTED_WITH_VALUE}: blocks forged cross-site requests."
            schema = JsonSchema(
                type = JsonType.STRING,
                enum = listOf(GenericElement(ApiHeaders.REQUESTED_WITH_VALUE)),
                default = GenericElement(ApiHeaders.REQUESTED_WITH_VALUE),
            )
        }
    }
}

/** Le travail bloquant (base, Argon2id) hors des fils de Ktor. */
suspend fun <T> blocking(block: () -> T): T = withContext(Dispatchers.IO + MDCContext()) { block() }
