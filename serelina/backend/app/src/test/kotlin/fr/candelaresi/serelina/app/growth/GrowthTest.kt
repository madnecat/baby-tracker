package fr.candelaresi.serelina.app.growth

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.editChild
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.CreateChildRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.GrowthMeasurementResponse
import fr.candelaresi.serelina.contract.GrowthResponse
import fr.candelaresi.serelina.contract.UpdateChildRequest
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

// L'horloge des tests est le 2026-03-29 à 01:30 UTC (FIXED_CLOCK) ; Léa est née le 2026-01-12 (2 mois révolus).

private fun growthPath(who: Someone, personId: String) =
    ApiPaths.HOUSEHOLD_PERSON_GROWTH.replace("{householdId}", who.householdId).replace("{personId}", personId)

private fun measurementPath(who: Someone, personId: String, id: String) =
    ApiPaths.HOUSEHOLD_PERSON_GROWTH_MEASUREMENT.replace("{householdId}", who.householdId).replace("{personId}", personId)
        .replace("{measurementId}", id)

private suspend fun HttpClient.growth(who: Someone, personId: String): HttpResponse = get(growthPath(who, personId)) { withBearer(who.token) }

private suspend fun HttpClient.addMeasurement(who: Someone, personId: String, request: GrowthMeasurementRequest): HttpResponse =
    post(growthPath(who, personId)) { withBearer(who.token); setBody(request) }

private val WEIGHED = GrowthMeasurementRequest(measuredOn = "2026-03-01", weightG = 4_850, lengthMm = 560, notes = "chez le médecin")

class GrowthTest {
    @Test
    fun `ajouter, lire avec les courbes OMS, corriger, supprimer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            assertEquals(200, client.setFeature(parent, lea.id, "growth", true).status.value)

            val created = client.addMeasurement(parent, lea.id, WEIGHED)
            assertEquals(201, created.status.value)
            val first = created.body<GrowthMeasurementResponse>()
            assertEquals(48, first.ageDays)
            assertEquals(parent.accountId, first.enteredBy)
            assertEquals("chez le médecin", first.notes)
            client.addMeasurement(parent, lea.id, GrowthMeasurementRequest(measuredOn = "2026-01-12", weightG = 3_400)).body<GrowthMeasurementResponse>()

            val growth = client.growth(parent, lea.id).body<GrowthResponse>()
            assertEquals("2026-01-12" to "female", growth.birthDate to growth.reference)
            assertEquals(listOf(3, 15, 50, 85, 97), growth.percentiles)
            assertEquals(listOf("2026-01-12", "2026-03-01"), growth.measurements.map { it.measuredOn })
            val curves = assertNotNull(growth.curves)
            assertEquals((0..3).toList(), curves.weight.map { it.ageMonths })
            assertEquals((0..3).toList(), curves.length.map { it.ageMonths })
            assertEquals(3_232, curves.weight.first().values[2])

            val corrected = client.put(measurementPath(parent, lea.id, first.id)) {
                withBearer(parent.token)
                setBody(GrowthMeasurementRequest(measuredOn = "2026-03-02", weightG = 4_900))
            }.body<GrowthMeasurementResponse>()
            assertEquals(Triple(4_900, null, null), Triple(corrected.weightG, corrected.lengthMm, corrected.notes))

            assertEquals(204, client.delete(measurementPath(parent, lea.id, first.id)) { withBearer(parent.token) }.status.value)
            assertEquals(ErrorCode.NOT_FOUND, client.delete(measurementPath(parent, lea.id, first.id)) { withBearer(parent.token) }.errorCode())
            assertEquals(1, client.growth(parent, lea.id).body<GrowthResponse>().measurements.size)
        }
    }

    @Test
    fun `sexe non precise - pas de courbes tant que la reference n'est pas choisie`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val sam = client.newChild(parent, CreateChildRequest(displayName = "Sam", birthDate = "2026-01-12"))
            val before = client.growth(parent, sam.id).body<GrowthResponse>()
            assertNull(before.reference)
            assertNull(before.curves)
            assertEquals(200, client.editChild(parent, sam.id, UpdateChildRequest(growthReference = "male")).status.value)
            val after = client.growth(parent, sam.id).body<GrowthResponse>()
            assertEquals("male", after.reference)
            assertEquals(3_346, assertNotNull(after.curves).weight.first().values[2])
        }
    }

    @Test
    fun `refus - fonction retiree, valeurs, enfant a venir, fiche adulte, aidant`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            assertEquals(ErrorCode.FEATURE_DISABLED, client.addMeasurement(parent, lea.id, WEIGHED).errorCode())
            client.setFeature(parent, lea.id, "growth", true)
            assertEquals(ErrorCode.VALIDATION_FAILED, client.addMeasurement(parent, lea.id, WEIGHED.copy(measuredOn = "2026-01-11")).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.addMeasurement(parent, lea.id, WEIGHED.copy(measuredOn = "01/03/2026")).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.addMeasurement(parent, lea.id, GrowthMeasurementRequest(measuredOn = "2026-03-01")).errorCode())

            val baby = client.newChild(parent, CreateChildRequest(dueDate = "2026-06-01"))
            client.setFeature(parent, baby.id, "growth", true)
            assertEquals(ErrorCode.VALIDATION_FAILED, client.addMeasurement(parent, baby.id, WEIGHED).errorCode())
            val expected = client.growth(parent, baby.id).body<GrowthResponse>()
            assertNull(expected.birthDate)
            assertNull(expected.curves)

            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }
            assertEquals(ErrorCode.NOT_FOUND, client.growth(parent, adult.id).errorCode())

            val m = client.addMeasurement(parent, lea.id, WEIGHED).body<GrowthMeasurementResponse>()
            // Une mesure ne se corrige que sous son enfant.
            assertEquals(
                ErrorCode.NOT_FOUND,
                client.put(measurementPath(parent, baby.id, m.id)) { withBearer(parent.token); setBody(WEIGHED) }.errorCode(),
            )
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.growth(nanny, lea.id).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.addMeasurement(nanny, lea.id, WEIGHED).errorCode())
            assertEquals(
                ErrorCode.FORBIDDEN_ROLE,
                client.put(measurementPath(nanny, lea.id, m.id)) { withBearer(nanny.token); setBody(WEIGHED) }.errorCode(),
            )
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.delete(measurementPath(nanny, lea.id, m.id)) { withBearer(nanny.token) }.errorCode())
            // Une mesure ne se supprime que sous son enfant ; un parent d'un autre foyer ne la voit pas.
            assertEquals(ErrorCode.NOT_FOUND, client.delete(measurementPath(parent, baby.id, m.id)) { withBearer(parent.token) }.errorCode())
            val stranger = client.someone(mailbox, "Noa")
            assertEquals(ErrorCode.NOT_FOUND, client.get(growthPath(parent, lea.id)) { withBearer(stranger.token) }.errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.delete(measurementPath(parent, lea.id, m.id)) { withBearer(stranger.token) }.errorCode())
            assertEquals(1, client.growth(parent, lea.id).body<GrowthResponse>().measurements.size)
        }
    }

    @Test
    fun `naissance corrigee apres coup - age ramene a 0, mesure toujours corrigeable`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            client.setFeature(parent, lea.id, "growth", true)
            val m = client.addMeasurement(parent, lea.id, GrowthMeasurementRequest(measuredOn = "2026-01-12", weightG = 3_400))
                .body<GrowthMeasurementResponse>()
            assertEquals(200, client.editChild(parent, lea.id, UpdateChildRequest(birthDate = "2026-01-20")).status.value)
            assertEquals(0, client.growth(parent, lea.id).body<GrowthResponse>().measurements.single().ageDays)
            val corrected = client.put(measurementPath(parent, lea.id, m.id)) {
                withBearer(parent.token)
                setBody(GrowthMeasurementRequest(measuredOn = "2026-01-12", weightG = 3_450))
            }
            assertEquals(200, corrected.status.value)
            assertEquals(3_450, corrected.body<GrowthMeasurementResponse>().weightG)
        }
    }
}
