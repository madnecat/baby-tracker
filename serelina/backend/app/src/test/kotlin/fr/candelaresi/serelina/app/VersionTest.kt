package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiJson
import fr.candelaresi.serelina.contract.VersionResponse
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class VersionTest {
    @Test
    fun `GET v1 version repond la version et l'heure du serveur, sans connexion`() = serelinaTest {
        val response = api().get("/v1/version")
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(VersionResponse("9.9.9-test", "2026-03-29T01:30:00Z"), ApiJson.decodeFromString<VersionResponse>(response.bodyAsText()))
    }

    @Test
    fun `chaque reponse porte un X-Request-Id tire au hasard, celui du client est ignore`() = serelinaTest {
        val sent = "client-choisi"
        val response = api().get("/v1/version") { header(ApiHeaders.REQUEST_ID, sent) }
        val id = response.headers[ApiHeaders.REQUEST_ID]!!
        assertNotEquals(sent, id)
        UUID.fromString(id)
    }
}
