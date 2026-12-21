package fr.candelaresi.serelina.app.account

import fr.candelaresi.serelina.app.LogCapture
import fr.candelaresi.serelina.app.TestClock
import fr.candelaresi.serelina.app.auth.PASSWORD
import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.auth.sessionCookie
import fr.candelaresi.serelina.app.auth.signupAndVerify
import fr.candelaresi.serelina.app.auth.uniqueEmail
import fr.candelaresi.serelina.app.auth.withBearer
import fr.candelaresi.serelina.app.auth.withCookie
import fr.candelaresi.serelina.app.event.newEvent
import fr.candelaresi.serelina.app.event.putRequest
import fr.candelaresi.serelina.app.export.exportOf
import fr.candelaresi.serelina.app.freezer.frozen
import fr.candelaresi.serelina.app.freezer.setFreezer
import fr.candelaresi.serelina.app.household.accept
import fr.candelaresi.serelina.app.household.changeRole
import fr.candelaresi.serelina.app.household.household
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.inspect
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.me
import fr.candelaresi.serelina.app.household.newInvitation
import fr.candelaresi.serelina.app.household.removeMember
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.household.token
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.person.newChild
import fr.candelaresi.serelina.app.person.setFeature
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.app.today.newMedication
import fr.candelaresi.serelina.contract.ApiHeaders
import fr.candelaresi.serelina.contract.ApiPaths
import fr.candelaresi.serelina.contract.DeleteAccountRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.GrowthMeasurementRequest
import fr.candelaresi.serelina.contract.MedicationRequest
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `POST /me/delete` (B-113) : ce qui part, ce qui reste, et pour qui. */
class AccountDeletionTest {
    @Test
    fun `il reste un parent - ses saisies d'enfant restent sans auteur, sa fiche adulte part`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val lea = client.newChild(alix)
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            val camilleSheet = client.adultOf(alix, "Camille")
            val diaper = client.newEvent(camille, putRequest(lea.id, "diaper", details = """{"wet":true,"dirty":false}"""))
            client.newEvent(camille, putRequest(camilleSheet, "temperature", details = """{"tenthsC":378}"""))
            val alixTemperature = client.newEvent(camille, putRequest(client.adultOf(alix, "Alix"), "temperature", details = """{"tenthsC":370}"""))
            client.newMedication(camille, camilleSheet, MedicationRequest(name = "Fer", doseAmount = 1.0, doseUnit = "tablet"))
            val sent = client.newInvitation(camille, "caregiver")

            assertEquals(204, client.deleteMe(camille).status.value)

            val household = client.householdOf(alix)
            assertEquals(listOf("Alix"), household.members.map { it.displayName })
            assertEquals(setOf("Alix", "Léa"), household.persons.map { it.displayName }.toSet())
            val left = client.exportOf(alix)
            assertEquals(setOf(diaper.id, alixTemperature.id), left.events.map { it.id }.toSet())
            assertTrue(left.events.all { it.enteredBy == null })
            assertTrue(left.medications.isEmpty())
            assertEquals(ErrorCode.INVITATION_INVALID, client.inspect(sent.token).errorCode())
            assertEquals(ErrorCode.UNAUTHENTICATED, client.get(ApiPaths.ME) { withBearer(camille.token) }.errorCode())
        }
    }

    @Test
    fun `dernier parent - tout le foyer part, l'aidant retrouve un foyer vide au meme fuseau`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix", timezone = "America/Montreal")
            client.newEvent(alix, putRequest(client.newChild(alix).id, "sleep"))
            val sam = client.join(alix, client.someone(mailbox, "Sam"), "caregiver")

            LogCapture().use { logs ->
                assertEquals(204, client.deleteMe(alix).status.value)
                val lines = logs.lines()
                assertEquals(1, lines.count { "account.deleted" in it })
                assertEquals(1, lines.count { "household.deleted" in it })
            }

            assertEquals(ErrorCode.NOT_FOUND, client.household(sam).errorCode())
            val own = checkNotNull(client.me(sam).household)
            assertNotEquals(alix.householdId, own.id)
            assertEquals("parent" to "America/Montreal", own.role to own.timezone)
            assertEquals(listOf("Sam"), client.householdOf(sam.copy(householdId = own.id)).persons.map { it.displayName })
        }
    }

    @Test
    fun `un aidant supprime son compte - le foyer ne perd que lui`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val lea = client.newChild(alix)
            val sam = client.join(alix, client.someone(mailbox, "Sam"), "caregiver")
            val sleep = client.newEvent(sam, putRequest(lea.id, "sleep"))

            assertEquals(204, client.deleteMe(sam).status.value)
            val left = client.exportOf(alix)
            assertEquals(listOf("Alix"), left.members.map { it.displayName })
            assertEquals(sleep.id, left.events.single().id)
            assertNull(left.events.single().enteredBy)
        }
    }

    @Test
    fun `mauvais mot de passe - rien ne part, puis la limite s'applique`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            assertEquals(ErrorCode.VALIDATION_FAILED, client.deleteMe(alix, "").errorCode())
            repeat(5) { assertEquals(ErrorCode.CURRENT_PASSWORD_WRONG, client.deleteMe(alix, "faux-mot-de-passe").errorCode()) }
            // Même le bon mot de passe attend : une session volée ne devine pas.
            assertEquals(ErrorCode.TOO_MANY_ATTEMPTS, client.deleteMe(alix).errorCode())
            assertEquals(200, client.meStatus(alix))
        }
    }

    @Test
    fun `sur le web le cookie est efface, et l'adresse peut resservir`() {
        val mailbox = InMemoryEmailSender()
        val clock = TestClock()
        serelinaTest(testDeps(mailbox = mailbox, clock = clock)) {
            val client = authClient()
            val email = uniqueEmail()
            val cookie = client.signupAndVerify(mailbox, email).sessionCookie()
            val deleted = client.post(ApiPaths.ME_DELETE) {
                withCookie(cookie)
                setBody(DeleteAccountRequest(PASSWORD))
            }
            assertEquals(204, deleted.status.value)
            val cleared = deleted.headers.getAll(HttpHeaders.SetCookie).orEmpty().single { it.startsWith("${ApiHeaders.SESSION_COOKIE}=") }
            assertTrue("Max-Age=0" in cleared, cleared)
            assertEquals(401, client.get(ApiPaths.ME) { withCookie(cookie) }.status.value)
            // Une nouvelle inscription avec la même adresse : un compte neuf.
            clock.advance(Duration.ofHours(2)) // la limite d'e-mails par adresse survit au compte
            client.signupAndVerify(mailbox, email)
        }
    }

    @Test
    fun `les deux parents suppriment leur compte en meme temps - il ne reste rien`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            client.newChild(alix)
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            val sam = client.join(alix, client.someone(mailbox, "Sam"), "caregiver")

            val statuses = coroutineScope { listOf(alix, camille).map { async { client.deleteMe(it).status.value } }.awaitAll() }
            assertEquals(listOf(204, 204), statuses)
            assertEquals(ErrorCode.NOT_FOUND, client.household(sam).errorCode())
            assertEquals("parent", client.me(sam).household?.role)
        }
    }

    @Test
    fun `parent, aidant, puis de nouveau parent - toutes ses fiches partent`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            client.newEvent(alix, putRequest(client.adultOf(alix, "Camille"), "temperature", details = """{"tenthsC":378}"""))
            assertEquals(204, client.changeRole(alix, camille.accountId, "caregiver").status.value)
            assertEquals(204, client.changeRole(alix, camille.accountId, "parent").status.value)
            assertEquals(2, client.householdOf(alix).persons.count { it.displayName == "Camille" })

            assertEquals(204, client.deleteMe(camille).status.value)
            val left = client.exportOf(alix)
            assertEquals(listOf("Alix"), left.persons.map { it.displayName })
            assertTrue(left.events.isEmpty())
        }
    }

    @Test
    fun `retire du foyer puis supprime - sa fiche y part aussi, ses saisies y restent sans auteur`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val lea = client.newChild(alix)
            client.setFeature(alix, lea.id, "growth", true)
            client.setFreezer(alix, true)
            val camille = client.join(alix, client.someone(mailbox, "Camille"), "parent")
            client.newEvent(camille, putRequest(client.adultOf(alix, "Camille"), "temperature", details = """{"tenthsC":378}"""))
            val sleep = client.newEvent(camille, putRequest(lea.id, "sleep"))
            val growth = ApiPaths.HOUSEHOLD_PERSON_GROWTH.replace("{householdId}", alix.householdId).replace("{personId}", lea.id)
            client.post(growth) { withBearer(camille.token); setBody(GrowthMeasurementRequest(measuredOn = "2026-03-01", weightG = 4_850)) }
            client.frozen(camille, 120)
            assertEquals(204, client.removeMember(alix, camille.accountId).status.value)

            assertEquals(204, client.deleteMe(camille).status.value)
            val left = client.exportOf(alix)
            assertEquals(setOf("Alix", "Léa"), left.persons.map { it.displayName }.toSet())
            assertEquals(listOf(sleep.id to null), left.events.map { it.id to it.enteredBy })
            assertEquals(listOf(null), left.growthMeasurements.map { it.enteredBy })
            assertEquals(listOf(null), left.freezerBags.map { it.enteredBy })
        }
    }

    @Test
    fun `accepter une invitation pendant que le dernier parent supprime son compte - chacun a un foyer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val sam = client.someone(mailbox, "Sam")
            val invitation = client.newInvitation(alix, "caregiver")

            val statuses = coroutineScope {
                listOf(
                    async { client.deleteMe(alix).status.value },
                    async { client.accept(sam, invitation.token).status.value },
                ).awaitAll()
            }
            assertEquals(204, statuses[0])
            // Acceptée juste avant, ou refusée : l'invitation est partie avec le foyer.
            assertTrue(statuses[1] in setOf(200, 410), "statuts : $statuses")
            assertEquals("parent", client.me(sam).household?.role)
            assertEquals(ErrorCode.NOT_FOUND, client.household(sam, alix.householdId).errorCode())
        }
    }
}
