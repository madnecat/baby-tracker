package fr.candelaresi.serelina.app

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApiDocsTest {
    @Test
    fun `la description OpenAPI est generee a partir des routes, sans les sondes`() = serelinaTest {
        val response = api().get("/docs/openapi.json")
        assertEquals(200, response.status.value)
        val doc = Json.parseToJsonElement(response.bodyAsText()).jsonObject
        val paths = doc["paths"]!!.jsonObject.keys
        assertTrue("/v1/version" in paths, paths.toString())
        assertFalse(paths.any { it.startsWith("/health") }, paths.toString())
        assertFalse(paths.any { it.startsWith("/docs") }, paths.toString())
    }

    @Test
    fun `la page de l'API s'affiche`() = serelinaTest {
        val response = api().get("/docs")
        assertEquals(200, response.status.value)
        assertTrue(response.bodyAsText().contains("swagger-ui"))
    }
}
