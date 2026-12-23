package fr.candelaresi.serelina.ui.live

import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.LiveNotice
import fr.candelaresi.serelina.ui.api.ApiClient
import fr.candelaresi.serelina.ui.api.catchingFailures
import fr.candelaresi.serelina.ui.api.with
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException

private const val READY_TIMEOUT_MILLIS = 10_000L

/** Une connexion au temps réel. Rend la main quand elle est finie, quelle qu'en soit la raison. */
internal fun interface LiveSocket {
    suspend fun listen(householdId: String, onNotice: suspend (LiveNotice) -> Unit)
}

/** La vraie : `GET /v1/households/{h}/live`. */
internal class ApiLiveSocket(private val client: ApiClient, private val trace: (Throwable) -> Unit) : LiveSocket {
    override suspend fun listen(householdId: String, onNotice: suspend (LiveNotice) -> Unit) =
        // Un refus ou une coupure : le navigateur n'en dit pas la raison, `LiveUpdates` la demande par un autre appel.
        catchingFailures({ listenUntilClosed(householdId, onNotice) }, trace)

    private suspend fun listenUntilClosed(householdId: String, onNotice: suspend (LiveNotice) -> Unit) = coroutineScope {
        // Le serveur parle le premier : sans message, la connexion ne s'est pas ouverte.
        val giveUp = launch {
            delay(READY_TIMEOUT_MILLIS)
            error("Pas de premier message")
        }
        client.webSocket(ApiPaths.HOUSEHOLD_LIVE.with(householdId)) {
            for (frame in incoming) {
                giveUp.cancel()
                (frame as? Frame.Text)?.let { readNotice(it.readText()) }?.let { onNotice(it) }
            }
        }
        giveUp.cancel()
    }
}

/** `null` : un avis illisible, à ignorer. */
private fun readNotice(text: String): LiveNotice? = try {
    ApiJson.decodeFromString<LiveNotice>(text)
} catch (_: SerializationException) {
    null
}
