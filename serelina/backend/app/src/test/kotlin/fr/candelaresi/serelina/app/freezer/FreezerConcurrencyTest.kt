package fr.candelaresi.serelina.app.freezer

import fr.candelaresi.serelina.app.auth.authClient
import fr.candelaresi.serelina.app.household.join
import fr.candelaresi.serelina.app.household.someone
import fr.candelaresi.serelina.app.mail.InMemoryEmailSender
import fr.candelaresi.serelina.app.serelinaTest
import fr.candelaresi.serelina.app.testDeps
import fr.candelaresi.serelina.contract.CreateFreezerBagRequest
import fr.candelaresi.serelina.contract.FreezerBagResponse
import io.ktor.client.call.body
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Deux téléphones en même temps (un parent et l'aidant) : le verrou du congélateur (`lockFreezer`) fait passer
// les écritures l'une après l'autre, sur l'état à jour.

class FreezerConcurrencyTest {
    @Test
    fun `quatre decongelations simultanees de la meme poche - une seule passe`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val aidant = client.join(parent, client.someone(mailbox, "Sacha"), "caregiver")
            client.setFreezer(parent, true)
            val bag = client.frozen(parent, 120)
            val statuses = coroutineScope {
                listOf(parent, aidant, parent, aidant).map { who -> async { client.thaw(who, bag.id).status.value } }.awaitAll()
            }
            assertEquals(listOf(200, 409, 409, 409), statuses.sorted())
        }
    }

    @Test
    fun `quatre congelations simultanees - quatre numeros differents, et l'interrupteur en meme temps sans 500`() {
        val mailbox = InMemoryEmailSender()
        serelinaTest(testDeps(mailbox = mailbox)) {
            val client = authClient()
            val parent = client.someone(mailbox, "Alix")
            val aidant = client.join(parent, client.someone(mailbox, "Sacha"), "caregiver")
            client.setFreezer(parent, true)
            val references = coroutineScope {
                listOf(parent, aidant, parent, aidant).map { who ->
                    async { client.freeze(who, CreateFreezerBagRequest(quantityMl = 100)).body<FreezerBagResponse>().reference }
                }.awaitAll()
            }
            assertEquals(listOf(1, 2, 3, 4), references.sorted())

            val statuses = coroutineScope {
                val writes = (1..3).map { async { client.freeze(aidant, CreateFreezerBagRequest(quantityMl = 50)).status.value } }
                val switches = listOf(true, true, true).map { on -> async { client.setFreezer(parent, on).status.value } }
                (writes + switches).awaitAll()
            }
            assertTrue(statuses.none { it >= 500 }, "aucune erreur serveur : $statuses")
        }
    }
}
