package fr.candelaresi.serelina.app.medication

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.event.deleteEvent
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.household.Someone
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.MedicationPresetResponse
import fr.candelaresi.serelina.contract.MedicationRequest
import fr.candelaresi.serelina.contract.MedicationResponse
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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

// L'horloge des tests est le 2026-03-29 à 01:30 UTC (FIXED_CLOCK).

private fun listPath(who: Someone, personId: String) =
    ApiPaths.HOUSEHOLD_PERSON_MEDICATIONS.replace("{householdId}", who.householdId).replace("{personId}", personId)

private fun medicationPath(who: Someone, id: String) =
    ApiPaths.HOUSEHOLD_MEDICATION.replace("{householdId}", who.householdId).replace("{medicationId}", id)

private suspend fun HttpClient.addMedication(who: Someone, personId: String, request: MedicationRequest): HttpResponse =
    post(listPath(who, personId)) { withBearer(who.token); setBody(request) }

private suspend fun HttpClient.medications(who: Someone, personId: String): HttpResponse = get(listPath(who, personId)) { withBearer(who.token) }

private val SYRUP = MedicationRequest(presetKey = "paracetamol", doseAmount = 2.5, doseUnit = "ml", intervalMinutes = 360, maxDosesPer24h = 4)

class MedicationsTest {
    @Test
    fun `preregalages, fiche d'enfant, une dose donne l'etat, modifier, retirer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)

            val presets = client.get(ApiPaths.MEDICATION_PRESETS) { withBearer(parent.token) }.body<List<MedicationPresetResponse>>()
            assertTrue(presets.filter { it.personKind == "child" }.all { it.doseAmount == null })
            assertEquals(setOf("paracetamol", "ibuprofen", "vitamin_d", "iron"), presets.map { it.key }.toSet())

            val created = client.addMedication(parent, lea.id, SYRUP)
            assertEquals(201, created.status.value)
            val syrup = created.body<MedicationResponse>()
            assertEquals("Paracetamol", syrup.name)
            assertTrue(syrup.state.canGiveNow)
            assertNull(syrup.state.nextPossibleAt)

            val dose = client.newEvent(parent, putRequest(lea.id, "medication", startedAt = "2026-03-29T01:00:00Z", medicationId = syrup.id))
            assertEquals(2.5, dose.details["doseAmount"].toString().toDouble())
            val state = checkNotNull(dose.medication).state
            assertFalse(state.canGiveNow)
            assertEquals("2026-03-29T07:00:00Z", state.nextPossibleAt)
            assertEquals(1, state.dosesLast24h)

            val edited = client.put(medicationPath(parent, syrup.id)) { withBearer(parent.token); setBody(SYRUP.copy(intervalMinutes = 240)) }
            assertEquals("2026-03-29T05:00:00Z", edited.body<MedicationResponse>().state.nextPossibleAt)
            assertEquals(listOf(syrup.id), client.medications(parent, lea.id).body<List<MedicationResponse>>().map { it.id })

            assertEquals(204, client.delete(medicationPath(parent, syrup.id)) { withBearer(parent.token) }.status.value)
            assertEquals(emptyList(), client.medications(parent, lea.id).body<List<MedicationResponse>>())
            assertEquals(ErrorCode.NOT_FOUND, client.delete(medicationPath(parent, syrup.id)) { withBearer(parent.token) }.errorCode())
            // Les prises restent ; une prise notée après coup sur une fiche retirée passe encore.
            assertEquals(204, client.deleteEvent(parent, dose.id).status.value)
            assertEquals(201, client.putEvent(parent, putRequest(lea.id, "medication", medicationId = syrup.id)).status.value)
        }
    }

    @Test
    fun `refus - preregalage d'adulte pour un enfant, regle impossible, fonction retiree`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            assertEquals(ErrorCode.VALIDATION_FAILED, client.addMedication(parent, lea.id, SYRUP.copy(presetKey = "codeine")).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.addMedication(parent, lea.id, SYRUP.copy(daily = true)).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.addMedication(parent, lea.id, MedicationRequest(name = " ")).errorCode())
            val custom = client.addMedication(parent, lea.id, MedicationRequest(name = "Sirop", daily = true))
            assertEquals(201, custom.status.value)
            assertEquals(false, custom.body<MedicationResponse>().state.givenToday)
            assertEquals(200, client.setFeature(parent, lea.id, "medication_temperature", false).status.value)
            assertEquals(ErrorCode.FEATURE_DISABLED, client.addMedication(parent, lea.id, SYRUP).errorCode())
        }
    }

    @Test
    fun `un aidant voit les fiches des enfants, ne les change pas, ne voit pas celles des parents`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            val syrup = client.addMedication(parent, lea.id, SYRUP).body<MedicationResponse>()
            val mine = client.addMedication(parent, adult.id, SYRUP.copy(doseAmount = 1.0, doseUnit = "g")).body<MedicationResponse>()

            assertEquals(listOf(syrup.id), client.medications(nanny, lea.id).body<List<MedicationResponse>>().map { it.id })
            assertEquals(ErrorCode.NOT_FOUND, client.medications(nanny, adult.id).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.addMedication(nanny, lea.id, SYRUP).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.delete(medicationPath(nanny, mine.id)) { withBearer(nanny.token) }.errorCode())
            // Donner une dose à un enfant reste ouvert à l'aidant (une saisie).
            assertEquals(201, client.putEvent(nanny, putRequest(lea.id, "medication", medicationId = syrup.id)).status.value)
        }
    }

    @Test
    fun `une fiche par preregalage - en double refuse, retiree puis rajoutee elle garde ses prises`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val syrup = client.addMedication(parent, lea.id, SYRUP).body<MedicationResponse>()
            assertEquals(ErrorCode.MEDICATION_ALREADY_EXISTS, client.addMedication(parent, lea.id, SYRUP).errorCode())
            // Deux prises à la même minute (deux parents) comptent deux fois.
            client.newEvent(parent, putRequest(lea.id, "medication", startedAt = "2026-03-29T01:00:00Z", medicationId = syrup.id))
            client.newEvent(parent, putRequest(lea.id, "medication", startedAt = "2026-03-29T01:00:00Z", medicationId = syrup.id))
            assertEquals(204, client.delete(medicationPath(parent, syrup.id)) { withBearer(parent.token) }.status.value)

            val back = client.addMedication(parent, lea.id, SYRUP.copy(maxDosesPer24h = 2))
            assertEquals(200, back.status.value)
            val restored = back.body<MedicationResponse>()
            assertEquals(syrup.id, restored.id)
            assertEquals(2, restored.state.dosesLast24h)
            assertFalse(restored.state.canGiveNow)
            assertEquals(listOf("2026-03-29T01:00:00Z", "2026-03-29T01:00:00Z"), restored.state.recentDoseTimes)

            val other = client.addMedication(parent, lea.id, MedicationRequest(name = "Sirop")).body<MedicationResponse>()
            assertEquals(ErrorCode.MEDICATION_ALREADY_EXISTS, client.addMedication(parent, lea.id, MedicationRequest(name = "sirop")).errorCode())
            assertEquals(
                ErrorCode.MEDICATION_ALREADY_EXISTS,
                client.put(medicationPath(parent, other.id)) { withBearer(parent.token); setBody(MedicationRequest(name = "Sirop")) }.let {
                    // Le même nom pour la même fiche passe ; c'est un autre nom déjà pris qui est refusé.
                    assertEquals(200, it.status.value)
                    client.addMedication(parent, lea.id, MedicationRequest(name = "Gouttes")).body<MedicationResponse>()
                    client.put(medicationPath(parent, other.id)) { withBearer(parent.token); setBody(MedicationRequest(name = "Gouttes")) }.errorCode()
                },
            )
        }
    }
}
