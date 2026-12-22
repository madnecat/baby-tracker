package fr.candelaresi.serelina.app.admin

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.signup
import fr.candelaresi.serelina.app.auth.signupRequest
import fr.candelaresi.serelina.app.auth.uniqueEmail
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.household.household
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.AdminHousehold
import fr.candelaresi.serelina.contract.AdminHouseholdsResponse
import fr.candelaresi.serelina.contract.AdminOverviewResponse
import fr.candelaresi.serelina.contract.AdminServerResponse
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.HttpHeaders
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Les chiffres, l'état du serveur et l'accès à l'administration (B-114 ; tests.md, « Isolation des foyers et accès »). */
class AdminStatsTest {
    @Test
    fun `chaque route d'administration refuse un compte ordinaire et une requete sans session`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val routes = listOf(
                "GET" to ApiPaths.ADMIN_OVERVIEW, "GET" to ApiPaths.ADMIN_HOUSEHOLDS, "GET" to ApiPaths.ADMIN_SERVER,
                "GET" to ApiPaths.ADMIN_ACTIONS, "GET" to ApiPaths.ADMIN_ANNOUNCEMENT, "PUT" to ApiPaths.ADMIN_ANNOUNCEMENT,
                "DELETE" to ApiPaths.ADMIN_ANNOUNCEMENT, "POST" to ApiPaths.ADMIN_ACCOUNTS_SEARCH,
                "POST" to ApiPaths.ADMIN_ACCOUNT_BLOCK, "POST" to ApiPaths.ADMIN_ACCOUNT_UNBLOCK, "POST" to ApiPaths.ADMIN_ACCOUNT_DELETE,
            )
            for ((verb, path) in routes) {
                suspend fun call(token: String?) = client.request(path.replace("{accountId}", parent.accountId)) {
                    method = HttpMethod.parse(verb)
                    token?.let { header(HttpHeaders.Authorization, "Bearer $it") }
                    if (verb != "GET") setBody("{}")
                }.errorCode()
                assertEquals(ErrorCode.FORBIDDEN_ROLE, call(parent.token), "$verb $path")
                assertEquals(ErrorCode.UNAUTHENTICATED, call(null), "$verb $path")
            }
        }
    }

    @Test
    fun `une ligne par foyer et des totaux, sans aucun prenom, et pas d'acces au foyer lui-meme`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            val before = client.adminGet(admin, ApiPaths.ADMIN_OVERVIEW).body<AdminOverviewResponse>()
            val parent = client.someone(mailbox, "Alix")
            val nanny = client.join(parent, client.someone(mailbox, "Gaby"), "caregiver")
            val lea = client.newChild(parent)
            client.newEvent(nanny, putRequest(lea.id, "sleep"))
            client.newEvent(parent, putRequest(lea.id, "diaper", details = """{"wet":true,"dirty":false}"""))

            val households = client.adminGet(admin, ApiPaths.ADMIN_HOUSEHOLDS)
            assertEquals(
                AdminHousehold(parent.householdId, members = 2, children = 1, entryCount = 2, "2026-03-29T01:30:00Z", "2026-03-29T01:30:00Z"),
                households.body<AdminHouseholdsResponse>().households.single { it.id == parent.householdId },
            )
            val overview = client.adminGet(admin, ApiPaths.ADMIN_OVERVIEW)
            val after = overview.body<AdminOverviewResponse>()
            assertEquals(before.households + 1, after.households)
            assertEquals(before.householdsThisMonth + 1, after.householdsThisMonth)
            assertEquals(before.householdsActiveLast7Days + 1, after.householdsActiveLast7Days)
            assertEquals(before.accounts + 2, after.accounts)
            assertEquals(before.caregivers + 1, after.caregivers)
            assertTrue(after.databaseBytes > 0)
            for (name in listOf("Alix", "Gaby", "Léa", "Dany", "example.test")) {
                assertFalse(name in households.bodyAsText() || name in overview.bodyAsText(), name)
            }
            assertEquals(ErrorCode.NOT_FOUND, client.household(admin, parent.householdId).errorCode())
        }
    }

    @Test
    fun `l'etat du serveur montre la derniere sauvegarde, et la derniere reussie si elle a echoue`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val admin = client.administrator(mailbox)
            // Dates lointaines : plus récentes que les lignes des autres tests, qui partagent la base.
            TestPostgres.connect(TestPostgres.backupSettings).use { conn ->
                conn.createStatement().use {
                    it.execute(
                        """INSERT INTO backup_runs (kind, started_at, finished_at, status, size_bytes, disk_free_percent) VALUES
                           ('nightly', '2100-01-01T02:15:00Z', '2100-01-01T02:16:00Z', 'ok', 5000, 61),
                           ('pre_migration', '2100-01-02T02:15:00Z', '2100-01-02T02:16:00Z', 'failed', NULL, 60)""",
                    )
                }
            }
            val before = client.adminGet(admin, ApiPaths.ADMIN_SERVER).body<AdminServerResponse>()
            assertEquals("9.9.9-test", before.version)
            assertEquals("failed" to null, before.lastBackup?.let { it.status to it.sizeBytes })
            assertEquals("pre_migration", before.lastBackup?.kind)
            assertEquals("2100-01-01T02:16:00Z", before.lastSuccessfulBackup?.finishedAt)
            assertEquals(5000L to 61, before.lastSuccessfulBackup?.let { it.sizeBytes to it.diskFreePercent })

            client.signup(signupRequest(uniqueEmail()))
            val after = client.adminGet(admin, ApiPaths.ADMIN_SERVER).body<AdminServerResponse>()
            assertTrue(after.unverifiedAccounts >= 1)
            assertTrue(after.unverifiedAccountsExpired < after.unverifiedAccounts, "le lien tout juste envoyé n'a pas expiré")
        }
    }
}
