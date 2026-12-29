package fr.candelaresi.serelina.app

import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
    fun `chaque route qui ecrit declare l'en-tete X-Requested-With et son 403`() = serelinaTest {
        val doc = Json.parseToJsonElement(api().get("/docs/openapi.json").bodyAsText()).jsonObject
        val writes = doc["paths"]!!.jsonObject.flatMap { (path, item) ->
            item.jsonObject.filterKeys { it in setOf("post", "put", "patch", "delete") }.map { (method, op) -> "$method $path" to op.jsonObject }
        }
        assertTrue(writes.isNotEmpty())
        writes.forEach { (name, op) ->
            val header = op["parameters"]?.jsonArray?.map { it.jsonObject }
                ?.firstOrNull { it["name"]?.jsonPrimitive?.content == "X-Requested-With" && it["in"]?.jsonPrimitive?.content == "header" }
            assertTrue(header != null, "$name : en-tete X-Requested-With non declare")
            assertEquals("serelina", header["schema"]!!.jsonObject["default"]?.jsonPrimitive?.content, name)
            val forbidden = op["responses"]!!.jsonObject["403"]?.jsonObject?.get("description")?.jsonPrimitive?.content.orEmpty()
            assertTrue("CLIENT_HEADER_MISSING" in forbidden, "$name : 403 CLIENT_HEADER_MISSING non documente")
        }
    }

    @Test
    fun `sans l'option, ni page ni description`() = serelinaTest(testDeps(apiDocs = false)) {
        for (path in listOf("/docs", "/docs/openapi.json")) assertEquals(404, api().get(path).status.value, path)
    }

    @Test
    fun `la page de l'API s'affiche`() = serelinaTest {
        val response = api().get("/docs")
        assertEquals(200, response.status.value)
        assertTrue(response.bodyAsText().contains("swagger-ui"))
    }
}
