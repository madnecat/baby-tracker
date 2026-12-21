package fr.candelaresi.serelina.app.export

import fr.candelaresi.serelina.app.LogCapture
import fr.candelaresi.serelina.app.account.newMedication
import fr.candelaresi.serelina.app.account.updateMe
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.freezer.discard
import fr.candelaresi.serelina.app.freezer.frozen
import fr.candelaresi.serelina.app.freezer.setFreezer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.me
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.HouseholdExport
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.UpdateMeRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

suspend fun HttpClient.export(who: Someone, format: String, householdId: String = who.householdId): HttpResponse =
    get(ApiPaths.HOUSEHOLD_EXPORT.replace("{householdId}", householdId) + "?format=$format") { withBearer(who.token) }

/** L'export JSON de ce foyer. */
suspend fun HttpClient.exportOf(who: Someone): HouseholdExport {
    val response = export(who, "json")
    assertEquals(200, response.status.value, "export")
    return response.body()
}

/** `GET /households/{h}/export` (B-113). L'horloge des tests est le 2026-03-29 à 01:30 UTC, soit 03:30 à Paris (heure d'été). */
class ExportTest {
    /** Léa, avec une donnée de chaque sorte, dont une fiche retirée, une fonction coupée et une poche jetée. */
    private suspend fun HttpClient.fill(parent: Someone) {
        val lea = newChild(parent)
        val syrup = newMedication(parent, lea.id, MedicationRequest(name = "=Sirop", doseAmount = 2.5, doseUnit = "ml"))
        newEvent(parent, putRequest(lea.id, "medication", details = """{"doseAmount":2.5,"doseUnit":"ml"}""", medicationId = syrup.id))
        newEvent(parent, putRequest(lea.id, "sleep", startedAt = "2026-03-29T00:30:00Z", endedAt = "2026-03-29T01:15:00Z"))
        newEvent(parent, putRequest(lea.id, "temperature", details = """{"tenthsC":378}"""))
        val sheet = ApiPaths.HOUSEHOLD_MEDICATION.replace("{householdId}", parent.householdId).replace("{medicationId}", syrup.id)
        assertEquals(204, delete(sheet) { withBearer(parent.token) }.status.value)

        setFeature(parent, lea.id, "growth", true)
        val growth = ApiPaths.HOUSEHOLD_PERSON_GROWTH.replace("{householdId}", parent.householdId).replace("{personId}", lea.id)
        post(growth) { withBearer(parent.token); setBody(GrowthMeasurementRequest(measuredOn = "2026-03-01", weightG = 4_850)) }
        setFeature(parent, lea.id, "growth", false)

        setFreezer(parent, true)
        discard(parent, frozen(parent, 120).id)
        setFreezer(parent, false)
    }

    @Test
    fun `le JSON contient tout, meme ce que les ecrans cachent, et rien d'un autre foyer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            client.fill(alix)
            client.fill(client.someone(mailbox, "Noa"))

            LogCapture().use { logs ->
                val response = client.export(alix, "json")
                assertEquals("attachment; filename=serelina-2026-03-29.json", response.headers[HttpHeaders.ContentDisposition])
                assertFalse(client.me(camille).email in response.bodyAsText(), "adresse d'un autre membre")
                val line = logs.lines().single { "household.exported" in it }
                assertTrue(alix.householdId in line)
            }

            val data = client.exportOf(alix)
            assertEquals(1, data.formatVersion)
            assertEquals("Alix", data.account.displayName)
            assertEquals(setOf("Alix", "Camille"), data.members.map { it.displayName }.toSet())
            assertEquals(setOf("Alix", "Camille", "Léa"), data.persons.map { it.displayName }.toSet())
            assertEquals(listOf("sleep", "medication", "temperature"), data.events.sortedBy { it.startedAt + it.type }.map { it.type })
            assertEquals(listOf("=Sirop" to true), data.medications.map { it.name to it.archived })
            assertEquals(listOf<Int?>(4_850), data.growthMeasurements.map { it.weightG })
            assertEquals(listOf("discarded"), data.freezerBags.map { it.status })
        }
    }

    @Test
    fun `le CSV est un ZIP d'un tableau par sujet, a l'heure du foyer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            client.fill(alix)

            val response = client.export(alix, "csv")
            assertEquals("application/zip", response.headers[HttpHeaders.ContentType])
            assertEquals("attachment; filename=serelina-2026-03-29.zip", response.headers[HttpHeaders.ContentDisposition])
            val files = unzip(response.bodyAsBytes())
            assertEquals(
                setOf("account", "household", "members", "persons", "events", "medications", "growth", "freezer"),
                files.keys.map { it.removeSuffix(".csv") }.toSet(),
            )

            val events = rows(files.getValue("events.csv"), ';')
            val sleep = events.single { it["type"] == "sleep" }
            // La nuit du passage à l'heure d'été : 01:30 puis 03:15 à Paris, 45 minutes en vrai.
            assertEquals(listOf("Léa", "2026-03-29 01:30:00", "2026-03-29 03:15:00", "45", "Alix"), listOf("person", "startedAt", "endedAt", "durationMinutes", "enteredBy").map(sleep::getValue))
            assertEquals("37,8", events.single { it["type"] == "temperature" }["temperatureC"])
            assertEquals(listOf("'=Sirop", "2,5"), events.single { it["type"] == "medication" }.let { listOf(it["medication"], it["doseAmount"]) })

            client.updateMe(alix, UpdateMeRequest(language = "en"))
            val english = rows(unzip(client.export(alix, "csv").bodyAsBytes()).getValue("events.csv"), ',')
            assertEquals("37.8", english.single { it["type"] == "temperature" }["temperatureC"])
        }
    }

    @Test
    fun `refus - aidant, autre foyer, format absent ou inconnu`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val sam = client.join(alix, client.someone(mailbox, "Sam"), "caregiver")
            val noa = client.someone(mailbox, "Noa")
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.export(sam, "json").errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.export(noa, "json", alix.householdId).errorCode())
            for (format in listOf("", "xlsx", "CSV")) assertEquals(ErrorCode.VALIDATION_FAILED, client.export(alix, format).errorCode())
        }
    }

    private fun unzip(bytes: ByteArray): Map<String, String> = ZipInputStream(bytes.inputStream()).use { zip ->
        generateSequence { zip.nextEntry }.associate { it.name to zip.readBytes().decodeToString() }
    }

    /** Les lignes par titre de colonne (sans guillemets dans ces données). */
    private fun rows(csv: String, separator: Char): List<Map<String, String>> {
        val lines = csv.removePrefix("\uFEFF").trimEnd().split("\r\n").map { it.split(separator) }
        return lines.drop(1).map { lines.first().zip(it).toMap() }
    }
}
