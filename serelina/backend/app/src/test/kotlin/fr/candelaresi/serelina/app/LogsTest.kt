package fr.candelaresi.serelina.app

import fr.candelaresi.serelina.app.logging.AppLog
import fr.candelaresi.serelina.app.logging.LogEvent
import io.ktor.client.request.get
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Les deux tests de logs prévus avec le squelette (docs/v1/tests.md, « Logs »). */
class LogsTest {
    @Test
    fun `le convertisseur de trace n'ecrit ni le message d'une exception ni celui de ses causes`() {
        LogCapture().use { logs ->
            val cause = SQLException("Key (email)=(alice@example.test) already exists")
            AppLog.error(LogEvent.HTTP_ERROR, IllegalStateException("prenom fictif Alice", cause))
            val line = logs.lines().single()
            assertFalse(line.contains("alice@example.test"), line)
            assertFalse(line.contains("Alice"), line)
            // Mais on sait quoi chercher : les classes et les lignes de code.
            assertContains(line, "java.lang.IllegalStateException")
            assertContains(line, "Caused by: java.sql.SQLException")
            assertContains(line, "LogsTest")
        }
    }

    @Test
    fun `la ligne http request contient le modele de la route, jamais le chemin reel ni la chaine de requete`() {
        LogCapture().use { logs ->
            serelinaTest(extra = { routing { get("/v1/test/households/{householdId}/things") { call.respondText("ok") } } }) {
                api().get("/v1/test/households/7f1c0d2e-0000-4000-8000-00000000abcd/things?token=jeton-fictif-secret")
                api().get("/v1/nexiste/pas?token=autre-jeton")
            }
            val lines = logs.lines().filter { it.contains("\"http.request\"") }
            assertEquals(2, lines.size, lines.joinToString("\n"))
            val first = Json.parseToJsonElement(lines[0]).jsonObject
            assertEquals("/v1/test/households/{householdId}/things", first["route"]!!.jsonPrimitive.content)
            assertEquals("GET", first["method"]!!.jsonPrimitive.content)
            assertEquals("200", first["status"]!!.jsonPrimitive.content)
            assertTrue(first["correlationId"]!!.jsonPrimitive.content.isNotBlank())
            assertEquals("9.9.9-test", first["version"]!!.jsonPrimitive.content)
            assertEquals("unmatched", Json.parseToJsonElement(lines[1]).jsonObject["route"]!!.jsonPrimitive.content)
            for (line in lines) {
                assertFalse(line.contains("7f1c0d2e"), line)
                assertFalse(line.contains("jeton"), line)
                assertFalse(line.contains("token"), line)
            }
        }
    }
}
