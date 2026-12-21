package fr.candelaresi.serelina.app.event

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.ApiError
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.EventResponse
import fr.candelaresi.serelina.contract.PatchEventRequest
import fr.candelaresi.serelina.domain.AccountId
import fr.candelaresi.serelina.domain.HouseholdId
import fr.candelaresi.serelina.domain.PersonId
import fr.candelaresi.serelina.persistence.testing.TestData
import fr.candelaresi.serelina.persistence.testing.TestPostgres
import io.ktor.client.call.body
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Noter, corriger, supprimer une saisie (B-107 ; api.md « Saisies et minuteurs »). */
class EventsTest {
    @Test
    fun `noter une saisie, la renvoyer apres une coupure, conflit si elle ne correspond pas`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val id = UUID.randomUUID().toString()
            val request = putRequest(lea.id, "bottle", details = """{"volumeMl":120,"contents":"formula"}""")
            val created = client.newEvent(parent, request, id)
            assertEquals("2026-03-29T01:00:00Z", created.endedAt)
            assertEquals(parent.accountId, created.enteredBy)
            assertEquals(details("""{"volumeMl":120,"contents":"formula"}"""), created.details)

            // Le même identifiant, même personne, même type : 200 et la saisie telle qu'elle est, sans rien changer.
            val again = client.putEvent(parent, request.copy(details = details("""{"volumeMl":90}""")), id)
            assertEquals(200, again.status.value)
            assertEquals(created, again.body<EventResponse>())
            assertEquals(ErrorCode.EVENT_ID_CONFLICT, client.putEvent(parent, request.copy(type = "diaper"), id).errorCode())
        }
    }

    @Test
    fun `refus - type desactive, details invalides, heures, personne inconnue`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            assertEquals(ErrorCode.FEATURE_DISABLED, client.putEvent(parent, putRequest(lea.id, "outing", endedAt = "2026-03-29T01:10:00Z")).errorCode())
            client.setFeature(parent, lea.id, "bottle", false)
            assertEquals(ErrorCode.FEATURE_DISABLED, client.putEvent(parent, putRequest(lea.id, "bottle", details = """{"volumeMl":120}""")).errorCode())
            assertEquals(ErrorCode.FEATURE_DISABLED, client.putEvent(parent, putRequest(lea.id, "contraction")).errorCode())
            val badDiaper = client.putEvent(parent, putRequest(lea.id, "diaper", details = """{"wet":"yes"}"""))
            assertEquals(400, badDiaper.status.value)
            assertEquals("details.wet", badDiaper.body<ApiError>().field)
            assertEquals(ErrorCode.EVENT_TIMES_INVALID, client.putEvent(parent, putRequest(lea.id, "sleep", endedAt = "2026-03-29T00:00:00Z")).errorCode())
            assertEquals(ErrorCode.EVENT_TIMES_INVALID, client.putEvent(parent, putRequest(lea.id, "diaper", startedAt = "2026-03-29T02:00:00Z", details = """{"wet":true}""")).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.putEvent(parent, putRequest(lea.id, "nap")).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.putEvent(parent, putRequest(lea.id, "sleep", startedAt = "hier")).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.putEvent(parent, putRequest(UUID.randomUUID().toString(), "sleep")).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.putEvent(parent, putRequest(lea.id, "sleep"), eventId = "pas-un-uuid").errorCode())
        }
    }

    @Test
    fun `corriger les heures et la qualite, supprimer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val feed = client.newEvent(
                parent,
                putRequest(lea.id, "breastfeeding", "2026-03-29T00:30:00Z", "2026-03-29T00:50:00Z", """{"firstSide":"left","sides":{"left":600,"right":600}}"""),
            )
            val patched = client.patchEvent(parent, feed.id, PatchEventRequest(endedAt = "2026-03-29T00:40:00Z", details = details("""{"quality":"efficient"}""")))
            assertEquals(200, patched.status.value)
            val body = patched.body<EventResponse>()
            assertEquals("2026-03-29T00:40:00Z", body.endedAt)
            assertEquals(details("""{"firstSide":"left","sides":{"left":300,"right":300},"quality":"efficient"}"""), body.details)
            assertEquals(ErrorCode.EVENT_TIMES_INVALID, client.patchEvent(parent, feed.id, PatchEventRequest(startedAt = "2026-03-29T00:45:00Z")).errorCode())

            assertEquals(204, client.deleteEvent(parent, feed.id).status.value)
            assertEquals(ErrorCode.NOT_FOUND, client.deleteEvent(parent, feed.id).errorCode())
            // « Annuler » renvoie la même saisie : elle est recréée.
            assertEquals(201, client.putEvent(parent, putRequest(lea.id, "sleep", endedAt = "2026-03-29T01:10:00Z"), feed.id).status.value)
        }
    }

    @Test
    fun `une prise de medicament copie la dose de la fiche de cette personne`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val tom = client.newChild(parent)
            // Les fiches de médicaments arrivent avec B-108 : écrites ici par les outils de test.
            val medication = TestData(TestPostgres.appSettings).use { data ->
                val foyer = TestData.Foyer(HouseholdId(UUID.fromString(parent.householdId)), AccountId(UUID.fromString(parent.accountId)), PersonId.random())
                data.unMedicament(foyer, PersonId(UUID.fromString(lea.id)))
            }.toString()
            val given = client.newEvent(parent, putRequest(lea.id, "medication", medicationId = medication))
            assertEquals(details("""{"doseAmount":2.5,"doseUnit":"ml"}"""), given.details)
            assertEquals(medication, given.medicationId)
            assertEquals(ErrorCode.VALIDATION_FAILED, client.putEvent(parent, putRequest(tom.id, "medication", medicationId = medication)).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.putEvent(parent, putRequest(lea.id, "medication")).errorCode())
        }
    }

    @Test
    fun `un aidant note pour les enfants, ne voit pas les fiches adultes, ne supprime que ses saisies`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val lea = client.newChild(parent)
            val nanny = client.join(parent, client.someone(mailbox, "Sam"), "caregiver")
            val adult = client.householdOf(parent).persons.single { it.kind == "adult" }

            val mine = client.newEvent(nanny, putRequest(lea.id, "diaper", details = """{"wet":true}"""))
            assertEquals(nanny.accountId, mine.enteredBy)
            val theirs = client.newEvent(parent, putRequest(lea.id, "bottle", details = """{"volumeMl":120}"""))
            val adultTemp = client.newEvent(parent, putRequest(adult.id, "temperature", details = """{"tenthsC":378}"""))

            assertEquals(ErrorCode.NOT_FOUND, client.putEvent(nanny, putRequest(adult.id, "temperature", details = """{"tenthsC":378}""")).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.patchEvent(nanny, adultTemp.id, PatchEventRequest(details = details("""{"tenthsC":380}"""))).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.patchEvent(nanny, theirs.id, PatchEventRequest(details = details("""{"volumeMl":90}"""))).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.deleteEvent(nanny, theirs.id).errorCode())
            // Un renvoi du même identifiant ne lui montre pas la saisie d'un parent.
            assertEquals(ErrorCode.EVENT_ID_CONFLICT, client.putEvent(nanny, putRequest(lea.id, "bottle", details = """{"volumeMl":120}"""), theirs.id).errorCode())
            assertEquals(200, client.patchEvent(nanny, mine.id, PatchEventRequest(details = details("""{"dirty":true}"""))).status.value)
            assertEquals(204, client.deleteEvent(nanny, mine.id).status.value)
            // Un minuteur d'un enfant, même démarré par un parent, l'aidant peut l'arrêter.
            val sleep = client.newEvent(parent, putRequest(lea.id, "sleep"))
            assertEquals(200, client.timer(nanny, sleep.id, "stop").status.value)
        }
    }

    @Test
    fun `un autre foyer ne voit rien, et le meme identifiant y est une autre saisie`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val other = client.someone(mailbox, "Noa")
            val lea = client.newChild(parent)
            val noe = client.newChild(other)
            val feed = client.newEvent(parent, putRequest(lea.id, "sleep"))
            assertEquals(ErrorCode.NOT_FOUND, client.putEvent(other, putRequest(lea.id, "sleep"), householdId = parent.householdId).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.timer(other, feed.id, "stop").errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.deleteEvent(other, feed.id).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.putEvent(other, putRequest(lea.id, "sleep")).errorCode())
            assertEquals(201, client.putEvent(other, putRequest(noe.id, "sleep"), feed.id).status.value)
            assertNull(client.timer(parent, feed.id, "stop").body<EventResponse>().medicationId)
        }
    }
}
