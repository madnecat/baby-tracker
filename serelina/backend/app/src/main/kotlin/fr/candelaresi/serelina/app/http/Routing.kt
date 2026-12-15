package fr.candelaresi.serelina.app.http

import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ErrorCode
import io.ktor.http.HttpStatusCode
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

/** Le travail bloquant (base, Argon2id) hors des fils de Ktor. */
suspend fun <T> blocking(block: () -> T): T = withContext(Dispatchers.IO + MDCContext()) { block() }
