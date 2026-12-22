package fr.candelaresi.serelina.app.legacy

import fr.candelaresi.serelina.app.TEST_DATABASE
import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.auth.PASSWORD
import fr.candelaresi.serelina.app.auth.appToken
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.export.export
import fr.candelaresi.serelina.app.export.exportOf
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.me
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.app.today.journalPeriod
import fr.candelaresi.serelina.app.today.todayOf
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.LoginRequest
import fr.candelaresi.serelina.contract.SessionResponse
import fr.candelaresi.serelina.domain.account.EmailAddress
import fr.candelaresi.serelina.legacy.ImportResult
import fr.candelaresi.serelina.legacy.LegacyDatabase
import fr.candelaresi.serelina.legacy.LegacyImport
import fr.candelaresi.serelina.legacy.ParentMapping
import fr.candelaresi.serelina.legacy.testing.AliceAndBob
import fr.candelaresi.serelina.persistence.account.findAccountByEmail
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import org.bouncycastle.crypto.generators.OpenBSDBCrypt
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Un foyer importé de la 0.20 (B-117), vu par l'API : le parent se connecte avec son mot de passe de la 0.20, sans
 * étape de plus, et chaque écran s'ouvre sur son historique.
 */
class ImportedHouseholdTest {
    @TempDir
    lateinit var folder: Path
    private val clock = TestClock(AliceAndBob.NOW)

    private fun imported(): AliceAndBob {
        val hash = OpenBSDBCrypt.generate("2b", PASSWORD.toCharArray(), "sel-fictif-16-oc".toByteArray(), 4)
        val home = AliceAndBob(folder, hash)
        val result = LegacyImport(TEST_DATABASE, clock).run(LegacyDatabase.read(home.file.path), ParentMapping.parse(home.mapping), save = true)
        assertIs<ImportResult.Done>(result)
        return home
    }

    private suspend fun HttpClient.login(email: String): Someone {
        val response = post(ApiPaths.AUTH_LOGIN) {
            header(ApiHeaders.CLIENT, ApiHeaders.CLIENT_ANDROID)
            setBody(LoginRequest(email, PASSWORD))
        }
        assertEquals(200, response.status.value)
        val me = response.body<SessionResponse>().me
        return Someone(response.appToken(), me.id, checkNotNull(me.household).id)
    }

    private fun hashOf(email: String) = TEST_DATABASE.central { findAccountByEmail(checkNotNull(EmailAddress.parse(email))) }?.passwordHash.orEmpty()

    @Test
    fun `la connexion avec le mot de passe de la 0_20 ouvre directement une session`() = serelinaTest(testDeps(clock = clock)) {
        val home = imported()
        val client = authClient()
        assertTrue(hashOf(home.aliceEmail).startsWith("\$2b\$"))
        val alice = client.login(home.aliceEmail)
        assertTrue(hashOf(home.aliceEmail).startsWith("\$argon2id\$"), "le hachage est converti à la connexion")
        // Et le mot de passe reste bon une fois converti.
        client.login(home.aliceEmail)

        val me = client.me(alice)
        assertEquals("Alice", me.displayName)
        assertNotNull(me.healthConsentAt)
        assertEquals(alice.householdId, client.login(home.bobEmail).householdId)
    }

    @Test
    fun `chaque ecran s'ouvre sur l'historique repris`() = serelinaTest(testDeps(clock = clock)) {
        val home = imported()
        val client = authClient()
        val alice = client.login(home.aliceEmail)
        val persons = client.exportOf(alice).persons
        val child = persons.single { it.kind == "child" }.id
        val mom = persons.single { it.displayName == "Alice" }.id

        suspend fun open(path: String, person: String = child): String {
            val url = path.replace("{householdId}", alice.householdId).replace("{personId}", person)
            val response = client.get(url) { withBearer(alice.token) }
            assertEquals(200, response.status.value, path)
            return response.body()
        }
        listOf(
            ApiPaths.HOUSEHOLD, ApiPaths.HOUSEHOLD_PERSON_TRENDS, ApiPaths.HOUSEHOLD_PERSON_JOURNAL_DAY,
            ApiPaths.HOUSEHOLD_PERSON_GROWTH, ApiPaths.HOUSEHOLD_FREEZER, ApiPaths.HOUSEHOLD_PERSON_MEDICATIONS,
        ).forEach { open(it) }
        listOf(ApiPaths.HOUSEHOLD_PERSON_MEDICATIONS, ApiPaths.HOUSEHOLD_PERSON_CONTRACTIONS, ApiPaths.HOUSEHOLD_PERSON_JOURNAL_DAY).forEach { open(it, mom) }

        assertEquals(200, client.journalPeriod(alice, child, view = "week").status.value)
        val today = client.todayOf(alice, child)
        assertEquals(emptyList(), today.timers.orEmpty(), "aucun minuteur repris")
        assertNotNull(today.last24h)
        assertEquals(6, today.quickEntry.freezerNextReference, "le numéro de la prochaine poche suit ceux de la 0.20")
    }

    @Test
    fun `l'export du foyer contient tout ce qui a ete repris`() = serelinaTest(testDeps(clock = clock)) {
        val home = imported()
        val client = authClient()
        val alice = client.login(home.aliceEmail)
        val export = client.exportOf(alice)
        assertEquals(AliceAndBob.EVENTS, export.events.size)
        assertEquals(AliceAndBob.MEDICATIONS, export.medications.size)
        assertEquals(1, export.medications.count { it.archived })
        assertEquals(2, export.growthMeasurements.size)
        assertEquals(5, export.freezerBags.size)
        assertEquals(200, client.export(alice, "csv").status.value)
    }
}
