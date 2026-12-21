package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.auth.errorCode
import fr.candelaresi.serelina.app.household.householdOf
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.me
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.ErrorCode
import fr.candelaresi.serelina.contract.FreezerBagResponse
import fr.candelaresi.serelina.contract.FreezerResponse
import fr.candelaresi.serelina.contract.UpdateFreezerBagRequest
import io.ktor.client.call.body
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FreezerTest {
    @Test
    fun `l'interrupteur du foyer - coupe par defaut, parents seulement, porte par me et le foyer`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val aidant = client.join(parent, client.someone(mailbox, "Sacha"), "caregiver")

            val off = client.freezerOf(parent)
            assertEquals(false to 0, off.enabled to off.bags.size)
            assertEquals(ErrorCode.FEATURE_DISABLED, client.freeze(parent, CreateFreezerBagRequest(quantityMl = 120)).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.setFreezer(aidant, true).errorCode())

            val on = client.setFreezer(parent, true)
            assertEquals(200, on.status.value)
            assertEquals(true, on.body<FreezerResponse>().enabled)
            assertEquals(true, client.me(aidant).household?.freezerEnabled)
            assertEquals(true, client.householdOf(parent).freezerEnabled)
            // Recouper l'interrupteur garde les poches ; la vue se lit encore.
            client.frozen(parent, 120)
            val kept = client.frozen(parent, 90)
            client.thaw(parent, kept.id)
            assertEquals(200, client.setFreezer(parent, false).status.value)
            assertEquals(false to 1, client.freezerOf(aidant).let { it.enabled to it.bags.size })
            // Coupé : toute écriture est refusée.
            val bag = client.freezerOf(parent).bags.single()
            assertEquals(ErrorCode.FEATURE_DISABLED, client.editBag(parent, bag.id, UpdateFreezerBagRequest(quantityMl = 10)).errorCode())
            assertEquals(ErrorCode.FEATURE_DISABLED, client.discard(aidant, bag.id).errorCode())
            assertEquals(ErrorCode.FEATURE_DISABLED, client.thaw(aidant, bag.id).errorCode())
            assertEquals(ErrorCode.FEATURE_DISABLED, client.unthaw(parent, kept.id).errorCode())
        }
    }

    @Test
    fun `congeler, lire, modifier, jeter - le stock est aux parents`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val aidant = client.join(parent, client.someone(mailbox, "Sacha"), "caregiver")
            client.setFreezer(parent, true)

            val first = client.frozen(parent, 120)
            assertEquals(1, first.reference)
            assertEquals("2026-03-29" to "2026-07-29", first.frozenOn to first.expiresOn)
            assertEquals("frozen" to 122, first.status to first.daysLeft)
            assertEquals(parent.accountId, first.enteredBy)
            // L'aidant ne tire pas de lait : il ne congèle, ne modifie ni ne jette (décision de Thomas du 21 déc.).
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.freeze(aidant, CreateFreezerBagRequest(quantityMl = 90)).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.editBag(aidant, first.id, UpdateFreezerBagRequest(quantityMl = 10)).errorCode())
            assertEquals(ErrorCode.FORBIDDEN_ROLE, client.discard(aidant, first.id).errorCode())
            val second = client.freeze(
                parent,
                CreateFreezerBagRequest(quantityMl = 90, frozenOn = "2026-03-20", expiresOn = "2026-04-02", notes = " gauche "),
            ).body<FreezerBagResponse>()
            assertEquals(2 to "gauche", second.reference to second.notes)

            val view = client.freezerOf(aidant)
            assertEquals(listOf(2, 1), view.bags.map { it.reference })
            assertEquals(2, view.summary.bagCount)
            assertEquals(210, view.summary.totalMl)
            assertEquals("2026-04-02" to 1, view.summary.nextExpiresOn to view.summary.expiringSoonCount)
            assertEquals(3 to 90, view.nextReference to view.lastQuantityMl)

            assertEquals(ErrorCode.FREEZER_REFERENCE_TAKEN, client.freeze(parent, CreateFreezerBagRequest(quantityMl = 50, reference = 1)).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.freeze(parent, CreateFreezerBagRequest(quantityMl = 501)).errorCode())
            assertEquals(ErrorCode.VALIDATION_FAILED, client.freeze(parent, CreateFreezerBagRequest(quantityMl = 50, frozenOn = "29/03")).errorCode())

            val edited = client.editBag(parent, first.id, UpdateFreezerBagRequest(quantityMl = 110, frozenOn = "2026-03-01", notes = "droit"))
            assertEquals(200, edited.status.value)
            assertEquals(Triple(110, "2026-07-01", "droit"), edited.body<FreezerBagResponse>().let { Triple(it.quantityMl, it.expiresOn, it.notes) })
            assertNull(client.editBag(parent, first.id, UpdateFreezerBagRequest(notes = "")).body<FreezerBagResponse>().notes)

            val gone = client.discard(parent, second.id).body<FreezerBagResponse>()
            assertEquals("discarded", gone.status)
            assertNull(gone.daysLeft)
            assertEquals(ErrorCode.FREEZER_BAG_NOT_FROZEN, client.discard(parent, second.id).errorCode())
            assertEquals(ErrorCode.FREEZER_BAG_NOT_FROZEN, client.editBag(parent, second.id, UpdateFreezerBagRequest(quantityMl = 10)).errorCode())
            assertEquals(listOf("discarded"), client.freezerOf(parent).history.map { it.status })
            // Un numéro ne sert qu'une fois, même quand sa poche n'est plus au congélateur (0.20) ; le suivant ne recule pas.
            assertEquals(ErrorCode.FREEZER_REFERENCE_TAKEN, client.freeze(parent, CreateFreezerBagRequest(quantityMl = 60, reference = 2)).errorCode())
            assertEquals(3, client.freezerOf(parent).nextReference)
            // Une date hors de la plage de la base : 400, jamais 500.
            assertEquals(ErrorCode.VALIDATION_FAILED, client.freeze(parent, CreateFreezerBagRequest(quantityMl = 50, expiresOn = "+6000000-01-01")).errorCode())
        }
    }

    @Test
    fun `un autre foyer ou une poche inconnue - 404`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val alix = client.someone(mailbox, "Alix")
            val noa = client.someone(mailbox, "Noa")
            client.setFreezer(alix, true)
            client.setFreezer(noa, true)
            val bag = client.frozen(alix, 120)
            assertEquals(ErrorCode.NOT_FOUND, client.freezer(noa, householdId = alix.householdId).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.freeze(noa, CreateFreezerBagRequest(quantityMl = 1), householdId = alix.householdId).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.discard(noa, bag.id).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.discard(alix, UUID.randomUUID().toString()).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.discard(alix, "pas-un-id").errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.thaw(noa, bag.id).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.editBag(noa, bag.id, UpdateFreezerBagRequest(quantityMl = 10)).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.unthaw(noa, bag.id).errorCode())
            assertEquals(ErrorCode.NOT_FOUND, client.thawPlan(noa.copy(householdId = alix.householdId), "100").errorCode())
        }
    }
}
