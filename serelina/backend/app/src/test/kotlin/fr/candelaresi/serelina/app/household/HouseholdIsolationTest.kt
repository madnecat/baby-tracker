package fr.candelaresi.serelina.app.household

import fr.candelaresi.serelina.app.Access
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.ROUTE_TABLE
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.freezer.frozen
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import io.ktor.client.HttpClient
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * L'isolation des foyers, route par route (docs/v1/tests.md) : chaque route `/households/{householdId}/…` de
 * [ROUTE_TABLE] est essayée avec de vrais identifiants d'un autre foyer, par une inconnue, par un ancien parent et par
 * l'aidant. Une nouvelle route sans exemple dans [Target.call] fait échouer le test : elle ne peut pas y échapper.
 */
class HouseholdIsolationTest {
    private val routes = ROUTE_TABLE.filterKeys { "/households/{householdId}" in it && "/admin/" !in it }

    @Test
    fun `aucune route ne donne acces a un autre foyer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val former = client.join(alix, client.someone(mailbox, "Noa"), "parent")
            val target = client.target(alix, client.join(alix, client.someone(mailbox, "Sam"), "caregiver"))
            assertEquals(204, client.removeMember(alix, former.accountId).status.value)
            val before = rowsOf(alix.householdId)

            for (outsider in listOf(client.someone(mailbox, "Bastien"), former)) {
                val own = checkNotNull(client.me(outsider).household).id
                for (route in routes.keys) {
                    // Le foyer d'Alix dans l'adresse : comme s'il n'existait pas.
                    val direct = client.send(outsider, target.call(route, alix.householdId))
                    assertEquals(404, direct.status.value, "$route, foyer d'un autre")
                    // Son propre foyer dans l'adresse, mais une personne, une saisie, une poche… d'Alix.
                    val mixed = target.call(route, own)
                    if (!mixed.namesTarget) continue
                    val response = client.send(outsider, mixed)
                    assertTrue(response.status.value in setOf(400, 404), "$route, identifiants d'un autre : ${response.status}")
                }
            }
            assertEquals(before, rowsOf(alix.householdId), "le foyer d'Alix n'a pas bougé")
        }
    }

    @Test
    fun `l'aidant n'a ni les routes des parents, ni leurs fiches`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val sam = client.join(alix, client.someone(mailbox, "Sam"), "caregiver")
            val target = client.target(alix, sam)
            val before = rowsOf(alix.householdId)
            for ((route, access) in routes) {
                if (access == Access.PARENT) {
                    assertEquals(403, client.send(sam, target.call(route, alix.householdId)).status.value, route)
                } else if ("{personId}" in route || "{eventId}" in route) {
                    val adult = target.copy(personId = target.adultId, eventId = target.adultEventId)
                    assertEquals(404, client.send(sam, adult.call(route, alix.householdId)).status.value, "$route, fiche adulte")
                }
            }
            assertEquals(before, rowsOf(alix.householdId))
        }
    }

    /** Sans ce contrôle, un exemple mal écrit répondrait 404 à tout le monde et les tests d'avant ne prouveraient rien. */
    @Test
    fun `les memes requetes trouvent leurs cibles pour le parent du foyer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            for (route in routes.keys - LIVE) {
                val client = authClient() // une adresse IP par route : 20 e-mails par heure et par adresse
                val alix = client.someone(mailbox, "Alix")
                val target = client.target(alix, client.join(alix, client.someone(mailbox, "Sam"), "caregiver"))
                val response = client.send(alix, target.call(route, alix.householdId))
                assertTrue(response.status.value in 200..299 || response.status.value == 409, "$route : ${response.status} ${response.bodyAsText().take(200)}")
            }
        }
    }

    private class Call(val method: String, val path: String, val body: String?, val namesTarget: Boolean)

    /** Les identifiants réels du foyer visé. */
    private data class Target(
        val personId: String,
        val adultId: String,
        val eventId: String,
        val adultEventId: String,
        val medicationId: String,
        val measurementId: String,
        val bagId: String,
        val invitationId: String,
        val accountId: String,
    ) {
        fun call(route: String, householdId: String): Call {
            val (method, template) = route.split(" ")
            val body = bodyOf(route)
            // Les contractions n'existent que sur une fiche adulte.
            val person = if (template.endsWith("/contractions")) adultId else personId
            val path = template.replace("{householdId}", householdId).replace("{personId}", person).replace("{eventId}", eventId)
                .replace("{medicationId}", medicationId).replace("{measurementId}", measurementId).replace("{bagId}", bagId)
                .replace("{invitationId}", invitationId).replace("{accountId}", accountId).replace("{feature}", "sleep")
            val ids = listOf(personId, adultId, eventId, medicationId, measurementId, bagId, invitationId, accountId)
            return Call(method, path + QUERIES[route].orEmpty(), body, ids.any { it in path || it in body.orEmpty() })
        }

        private fun bodyOf(route: String): String? {
            val (method, template) = route.split(" ")
            if (method == "GET" || method == "DELETE") return null
            return when (template.removePrefix("/v1/households/{householdId}")) {
                "" -> """{"nightStart":"20:00"}"""
                "/invitations" -> """{"role":"parent"}"""
                "/persons" -> """{"displayName":"Lou","birthDate":"2026-02-01","sex":"female"}"""
                "/persons/{personId}" -> """{"displayName":"Lou"}"""
                "/persons/{personId}/birth" -> """{"birthDate":"2026-03-01"}"""
                "/persons/{personId}/features/{feature}" -> """{"enabled":false}"""
                "/events/{eventId}" ->
                    if (method == "PUT") """{"personId":"$personId","type":"sleep","startedAt":"2026-03-29T01:00:00Z","details":{}}"""
                    else """{"startedAt":"2026-03-29T00:30:00Z"}"""
                "/events/{eventId}/timer" -> """{"action":"stop"}"""
                "/persons/{personId}/medications" -> """{"presetKey":"ibuprofen","doseAmount":2.5,"doseUnit":"ml","intervalMinutes":360}"""
                "/medications/{medicationId}" -> """{"presetKey":"paracetamol","doseAmount":5,"doseUnit":"ml","intervalMinutes":360}"""
                "/persons/{personId}/growth", "/persons/{personId}/growth/{measurementId}" -> """{"measuredOn":"2026-03-02","weightG":5000}"""
                "/freezer/bags" -> """{"quantityMl":90}"""
                "/freezer/bags/{bagId}" -> """{"quantityMl":90}"""
                "/freezer/bags/{bagId}/discard" -> null
                "/freezer/thaw", "/freezer/unthaw" -> """{"bagIds":["$bagId"]}"""
                "/display-preferences" -> """{"displayedPersonId":"$personId"}"""
                else -> error("Nouvelle route : lui donner un exemple de corps ici ($route)")
            }
        }
    }

    private suspend fun HttpClient.target(parent: Someone, caregiver: Someone): Target {
        val lea = newChild(parent)
        assertEquals(200, setFeature(parent, lea.id, "growth", true).status.value)
        assertEquals(200, setFeature(parent, lea.id, "medication_temperature", true).status.value)
        val adult = householdOf(parent).persons.first { it.kind == "adult" && it.displayName == "Alix" }
        val person = "/v1/households/${parent.householdId}/persons/${lea.id}"
        return Target(
            personId = lea.id,
            adultId = adult.id,
            eventId = newEvent(parent, putRequest(lea.id, "sleep")).id,
            adultEventId = newEvent(parent, putRequest(adult.id, "temperature", details = """{"tenthsC":378}""")).id,
            medicationId = created(parent, "$person/medications", """{"presetKey":"paracetamol","doseAmount":2.5,"doseUnit":"ml","intervalMinutes":360}"""),
            measurementId = created(parent, "$person/growth", """{"measuredOn":"2026-03-01","weightG":4850}"""),
            bagId = frozen(parent, 120).id,
            invitationId = newInvitation(parent, "caregiver").id,
            accountId = caregiver.accountId,
        )
    }

    private suspend fun HttpClient.created(who: Someone, path: String, body: String): String {
        val response = send(who, Call("POST", path, body, namesTarget = true))
        assertEquals(201, response.status.value, path)
        return Json.parseToJsonElement(response.bodyAsText()).jsonObject.getValue("id").jsonPrimitive.content
    }

    private suspend fun HttpClient.send(who: Someone, call: Call): HttpResponse = request(call.path) {
        method = HttpMethod.parse(call.method)
        withBearer(who.token)
        call.body?.let { setBody(Json.parseToJsonElement(it)) }
    }

    /** Toutes les lignes du foyer, dans toutes les tables qui portent `household_id`, relues par le superutilisateur. */
    private fun rowsOf(householdId: String): Map<String, String> = TestPostgres.superuserConnection().use { connection ->
        val tables = connection.createStatement().use { statement ->
            statement.executeQuery(
                "SELECT c.table_name FROM information_schema.columns c JOIN information_schema.tables t USING (table_schema, table_name) " +
                    "WHERE c.table_schema = 'serelina' AND c.column_name = 'household_id' AND t.table_type = 'BASE TABLE'",
            ).use { rows -> buildList { while (rows.next()) add(rows.getString(1)) } }
        }
        assertTrue("events" in tables && "persons" in tables)
        (tables.map { it to "household_id" } + ("households" to "id")).associate { (table, key) ->
            table to connection.prepareStatement(
                "SELECT coalesce(string_agg(t::text, '|' ORDER BY t::text), '') FROM serelina.$table t WHERE $key = ?::uuid",
            ).use { statement ->
                statement.setString(1, householdId)
                statement.executeQuery().use { it.next(); it.getString(1) }
            }
        }
    }

    private companion object {
        /** Demande une connexion WebSocket : son accès réussi est vérifié par `LiveTest`. */
        const val LIVE = "GET /v1/households/{householdId}/live"
        val QUERIES = mapOf(
            "GET /v1/households/{householdId}/freezer/thaw-plan" to "?targetMl=100",
            "GET /v1/households/{householdId}/persons/{personId}/journal/period" to "?view=week",
            "GET /v1/households/{householdId}/export" to "?format=json",
        )
    }
}
